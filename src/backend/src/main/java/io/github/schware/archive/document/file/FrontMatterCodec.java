package io.github.schware.archive.document.file;

import io.github.schware.archive.document.DocumentScope;
import io.github.schware.archive.document.Keywords;
import io.github.schware.archive.document.OwnerIds;
import io.github.schware.archive.document.DocumentRules;
import io.github.schware.archive.common.value.InvalidFileValueException;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.api.lowlevel.Parse;
import org.snakeyaml.engine.v2.events.AliasEvent;
import org.snakeyaml.engine.v2.events.Event;
import org.snakeyaml.engine.v2.events.NodeEvent;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;
import org.snakeyaml.engine.v2.schema.FailsafeSchema;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Front Matter + 본문으로 된 문서 파일을 만들고 읽는다 (DOC-03~07, STO-01, TKIK001-D017, D019).
 *
 * <p>파일 형식:
 * <pre>
 * ---
 * uuid: "..."
 * title: "..."
 * ...
 * ---
 * 본문(Markdown)
 * </pre>
 *
 * <p>쓰기: 서버가 정해진 순서로 만들고 모든 문자열 값을 큰따옴표로 감싼다. 사람이 쓴 YAML을 받지 않는다(D017).
 *
 * <p>읽기 (D019):
 * <ul>
 *   <li>파일 전체가 {@value DocumentRules#MAX_FILE_BYTES} 바이트를 넘으면 파싱 전에 거부한다(DOC-06).</li>
 *   <li>SnakeYAML Engine(YAML 1.2)의 Failsafe 스키마로 읽는다. 값은 모두 문자열·목록·맵이고 Java 객체를 만들지 않는다.</li>
 *   <li>Alias({@code *a})나 Anchor({@code &a})가 하나라도 있으면 거부한다.</li>
 *   <li>모르는 필드, 중복 키, 빠진 필수 필드는 거부한다. 값은 {@link DocumentRules}로 다시 검사한다.</li>
 * </ul>
 * 상태가 없어 여러 스레드에서 같이 써도 된다.
 */
public class FrontMatterCodec {

    private static final String DELIMITER = "---";
    private static final Set<String> REQUIRED = Set.of("uuid", "title", "type", "scope", "owner_id",
            "created_at", "updated_at");
    private static final Set<String> OPTIONAL = Set.of("summary", "keywords");

    /**
     * 문서 파일 내용을 만든다.
     *
     * @param fm   Front Matter. 값은 {@link DocumentRules}에 맞아야 한다
     * @param body 본문. null이면 빈 본문
     * @return 파일 내용 (UTF-8로 저장한다)
     * @throws InvalidFileValueException 값이 규칙에 맞지 않을 때
     */
    public String write(FrontMatter fm, String body) {
        validate(fm);
        StringBuilder sb = new StringBuilder(256 + (body == null ? 0 : body.length()));
        sb.append(DELIMITER).append('\n');
        field(sb, "uuid", fm.uuid());
        field(sb, "title", fm.title());
        field(sb, "type", fm.type());
        field(sb, "scope", fm.scope());
        field(sb, "owner_id", fm.ownerId());
        if (fm.summary() != null) {
            field(sb, "summary", fm.summary());
        }
        if (fm.keywords().isEmpty()) {
            sb.append("keywords: []\n");
        } else {
            sb.append("keywords:\n");
            for (String k : fm.keywords()) {
                sb.append("  - ").append(quote(k)).append('\n');
            }
        }
        field(sb, "created_at", fm.createdAt().toString());
        field(sb, "updated_at", fm.updatedAt().toString());
        sb.append(DELIMITER).append('\n');
        if (body != null) {
            sb.append(body);
        }
        return sb.toString();
    }

    /**
     * 문서 파일 내용을 읽는다.
     *
     * @param content 파일 내용
     * @return Front Matter와 본문
     * @throws InvalidFileValueException 크기 초과, 형식 오류, Alias·Anchor, 모르는·빠진·중복 필드, 규칙에 맞지 않는 값
     */
    public Parsed read(String content) {
        if (content == null) {
            throw new InvalidFileValueException("document is empty");
        }
        if (content.getBytes(StandardCharsets.UTF_8).length > DocumentRules.MAX_FILE_BYTES) {
            throw new InvalidFileValueException("document exceeds " + DocumentRules.MAX_FILE_BYTES + " bytes");
        }
        String text = content.replace("\r\n", "\n");
        if (!text.startsWith(DELIMITER + "\n")) {
            throw new InvalidFileValueException("front matter must start with '---'");
        }
        int start = DELIMITER.length() + 1;
        int end = text.indexOf("\n" + DELIMITER + "\n", start - 1);
        int bodyStart;
        if (end >= 0) {
            bodyStart = end + DELIMITER.length() + 2;
        } else if (text.endsWith("\n" + DELIMITER)) {
            end = text.length() - DELIMITER.length() - 1;
            bodyStart = text.length();
        } else {
            throw new InvalidFileValueException("front matter must end with '---'");
        }
        String yaml = text.substring(start, Math.max(start, end + 1));
        Map<String, Object> map = parseYaml(yaml);
        FrontMatter fm = toFrontMatter(map);
        validate(fm);
        return new Parsed(fm, text.substring(bodyStart));
    }

    private static Map<String, Object> parseYaml(String yaml) {
        LoadSettings settings = LoadSettings.builder()
                .setSchema(new FailsafeSchema())
                .setAllowDuplicateKeys(false)
                .setAllowRecursiveKeys(false)
                .setMaxAliasesForCollections(0)
                .setCodePointLimit(DocumentRules.MAX_FILE_BYTES)
                .setUseMarks(false)
                .build();
        try {
            for (Event e : new Parse(settings).parseString(yaml)) {
                if (e instanceof AliasEvent || (e instanceof NodeEvent n && n.getAnchor().isPresent())) {
                    throw new InvalidFileValueException("front matter must not use YAML alias or anchor");
                }
            }
            Object root = new Load(settings).loadFromString(yaml);
            if (!(root instanceof Map<?, ?> raw)) {
                throw new InvalidFileValueException("front matter must be a mapping");
            }
            Map<String, Object> map = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : raw.entrySet()) {
                if (!(entry.getKey() instanceof String key)) {
                    throw new InvalidFileValueException("front matter keys must be strings");
                }
                map.put(key, entry.getValue());
            }
            return map;
        } catch (YamlEngineException e) {
            // 파서 메시지에는 입력 일부가 들어갈 수 있어 그대로 내보내지 않는다.
            throw new InvalidFileValueException("front matter is not valid YAML");
        }
    }

    private static FrontMatter toFrontMatter(Map<String, Object> map) {
        for (String key : map.keySet()) {
            if (!REQUIRED.contains(key) && !OPTIONAL.contains(key)) {
                throw new InvalidFileValueException("front matter has unknown field '" + key + "'");
            }
        }
        for (String key : REQUIRED) {
            if (!map.containsKey(key)) {
                throw new InvalidFileValueException("front matter is missing '" + key + "'");
            }
        }
        return new FrontMatter(str(map, "uuid"), str(map, "title"), str(map, "type"), str(map, "scope"),
                str(map, "owner_id"), map.containsKey("summary") ? str(map, "summary") : null,
                list(map.get("keywords")), instant(str(map, "created_at")), instant(str(map, "updated_at")));
    }

    private static String str(Map<String, Object> map, String key) {
        if (!(map.get(key) instanceof String s)) {
            throw new InvalidFileValueException("front matter '" + key + "' must be a string");
        }
        return s;
    }

    private static List<String> list(Object value) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> items)) {
            throw new InvalidFileValueException("front matter 'keywords' must be a list");
        }
        List<String> out = new ArrayList<>(items.size());
        for (Object item : items) {
            if (!(item instanceof String s)) {
                throw new InvalidFileValueException("front matter 'keywords' items must be strings");
            }
            out.add(s);
        }
        return out;
    }

    private static Instant instant(String value) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new InvalidFileValueException("front matter time must be UTC ISO-8601");
        }
    }

    private static void validate(FrontMatter fm) {
        try {
            UUID parsed = UUID.fromString(fm.uuid());
            if (!parsed.toString().equals(fm.uuid())) {
                throw new InvalidFileValueException("uuid must be lowercase 36 characters");
            }
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new InvalidFileValueException("uuid is not valid");
        }
        DocumentRules.checkTitle(fm.title());
        DocumentRules.checkSummary(fm.summary());
        // 파일 검사는 코드 모양만 본다. DB를 볼 수 없는 자리다(TKIK001-D033, 검토 R-1).
        DocumentRules.checkTypeCode(fm.type());
        DocumentScope.fromFileValue(fm.scope());
        OwnerIds.fromFileValue(fm.ownerId());
        if (!Keywords.normalize(fm.keywords()).equals(fm.keywords())) {
            throw new InvalidFileValueException("keywords are not normalized");
        }
        if (fm.createdAt() == null || fm.updatedAt() == null) {
            throw new InvalidFileValueException("created_at and updated_at are required");
        }
    }

    private static void field(StringBuilder sb, String key, String value) {
        sb.append(key).append(": ").append(quote(value)).append('\n');
    }

    /** YAML 큰따옴표 문자열. 큰따옴표·역슬래시·제어문자를 이스케이프한다. */
    static String quote(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2).append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\t' -> sb.append("\\t");
                case '\r' -> sb.append("\\r");
                default -> {
                    if (c < 0x20 || c == 0x7f || c == ' ' || c == ' ' || c == '\u0085' || c == '﻿') {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    /**
     * 읽은 문서.
     *
     * @param frontMatter Front Matter
     * @param body        본문 (Front Matter를 뗀 Markdown)
     */
    public record Parsed(FrontMatter frontMatter, String body) {
    }
}
