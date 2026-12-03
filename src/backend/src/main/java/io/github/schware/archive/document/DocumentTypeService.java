package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/**
 * 문서 유형 공통코드의 조회·추가·수정과 문서 저장 때의 유형 검사 (TKIK001-D033).
 *
 * <ul>
 *   <li>지우지 않는다. {@code use_yn}을 {@code N}으로 바꾸면 사용 중지, {@code Y}로 바꾸면 되살아난다(결론 2).</li>
 *   <li>코드는 만든 뒤 바꾸지 않는다(결론 1). 수정은 표시 이름·본문 틀·순서·사용 여부만.</li>
 *   <li>감사 이벤트는 남기지 않고 앱 log에만 남긴다. 본문 틀 내용은 log에 넣지 않는다(결론 9).</li>
 * </ul>
 */
@Service
public class DocumentTypeService {

    private static final Logger log = LoggerFactory.getLogger(DocumentTypeService.class);
    /** 화면 순서 범위 */
    static final int MAX_SORT_ORDER = 9999;
    /** 순서를 주지 않으면 맨 뒤 + 이 간격 */
    static final int SORT_STEP = 10;

    private final DocumentTypeRepository types;

    /**
     * @param types 유형 저장소
     */
    public DocumentTypeService(DocumentTypeRepository types) {
        this.types = types;
    }

    /**
     * 모든 유형 (사용 중지 포함). 관리 화면, 새 문서 폼, 거르기 목록이 쓴다.
     *
     * @return {@code sort_order}, {@code code} 순서
     */
    @Transactional(readOnly = true)
    public List<DocumentTypeView> list() {
        return types.findAllByOrderBySortOrderAscCodeAsc().stream().map(DocumentTypeView::of).toList();
    }

    /**
     * 유형을 추가한다.
     *
     * @param input 코드·표시 이름·본문 틀·순서·사용 여부
     * @return 만든 유형
     * @throws InvalidFileValueException     입력이 규칙에 맞지 않을 때 (400)
     * @throws DocumentTypeExistsException 같은 코드가 이미 있을 때 (409, 사용 중지 유형 포함)
     */
    @Transactional
    public DocumentTypeView create(DocumentTypeInput input) {
        if (input == null) {
            throw new InvalidFileValueException("request body is required");
        }
        String code = input.code();
        DocumentRules.checkTypeCode(code);
        if (types.existsById(code)) {
            throw new DocumentTypeExistsException();
        }
        String name = cleanName(input.displayName());
        String template = cleanTemplate(input.bodyTemplate());
        int order = input.sortOrder() == null ? nextSortOrder() : checkSortOrder(input.sortOrder());
        boolean use = input.useYn() == null || parseUseYn(input.useYn());
        DocumentType saved;
        try {
            saved = types.saveAndFlush(new DocumentType(code, name, template, order, use));
        } catch (DataIntegrityViolationException e) {
            // 같은 코드를 거의 동시에 두 번 추가한 경우
            throw new DocumentTypeExistsException();
        }
        log.info("document type created code={} sortOrder={} useYn={}", code, order, use ? "Y" : "N");
        return DocumentTypeView.of(saved);
    }

    /**
     * 유형의 표시 이름·본문 틀·순서·사용 여부를 바꾼다. 코드는 바꾸지 않는다.
     *
     * @param code  바꿀 유형 코드
     * @param input 새 값. {@code code}는 무시한다. 모든 값이 필요하다(본문 틀은 없으면 빈 틀)
     * @return 바뀐 유형
     * @throws DocumentTypeNotFoundException 없는 코드 (404)
     * @throws InvalidFileValueException     입력이 규칙에 맞지 않을 때 (400)
     */
    @Transactional
    public DocumentTypeView update(String code, DocumentTypeInput input) {
        if (input == null) {
            throw new InvalidFileValueException("request body is required");
        }
        DocumentType t = types.findById(code == null ? "" : code).orElseThrow(DocumentTypeNotFoundException::new);
        String name = cleanName(input.displayName());
        String template = cleanTemplate(input.bodyTemplate());
        if (input.sortOrder() == null) {
            throw new InvalidFileValueException("sort order is required");
        }
        int order = checkSortOrder(input.sortOrder());
        if (input.useYn() == null) {
            throw new InvalidFileValueException("useYn is required");
        }
        boolean use = parseUseYn(input.useYn());
        List<String> changed = new ArrayList<>();
        if (!t.getDisplayName().equals(name)) changed.add("displayName");
        if (!t.getBodyTemplate().equals(template)) changed.add("bodyTemplate");
        if (t.getSortOrder() != order) changed.add("sortOrder");
        if (t.isInUse() != use) changed.add("useYn");
        t.change(name, template, order, use);
        types.flush();
        log.info("document type updated code={} changed={} useYn={}", t.getCode(), changed, use ? "Y" : "N");
        return DocumentTypeView.of(t);
    }

    /**
     * 문서 저장 때 유형을 검사한다 (D033 결론 2, 검토 R-4).
     *
     * <ul>
     *   <li>코드 모양이 틀리면 거부</li>
     *   <li>표에 없으면 거부</li>
     *   <li>사용 중지({@code N}) 유형은 지금 문서의 유형과 같을 때만 허용. 새 문서나 다른 유형에서 바꾸는 것은 거부</li>
     * </ul>
     *
     * @param code        요청한 유형 코드
     * @param currentCode 고치는 문서의 지금 유형. 새 문서면 null
     * @throws InvalidFileValueException 쓸 수 없는 유형 (400)
     */
    @Transactional(readOnly = true)
    public void checkSelectable(String code, String currentCode) {
        DocumentRules.checkTypeCode(code);
        DocumentType t = types.findById(code)
                .orElseThrow(() -> new InvalidFileValueException("type is not registered"));
        if (!t.isInUse() && !Objects.equals(code, currentCode)) {
            throw new InvalidFileValueException("type is not in use");
        }
    }

    /**
     * 코드 → 표시 이름 (공개 응답의 {@code typeName}, D033 결론 8).
     *
     * @return 모든 유형의 표시 이름
     */
    @Transactional(readOnly = true)
    public Map<String, String> displayNames() {
        Map<String, String> out = new LinkedHashMap<>();
        for (DocumentType t : types.findAllByOrderBySortOrderAscCodeAsc()) {
            out.put(t.getCode(), t.getDisplayName());
        }
        return out;
    }

    /**
     * 표에 없는 코드만 골라 낸다 (Re-index 검사 단계, D033 결론 6). DB에 쓰지 않는다(검토 R-9).
     *
     * @param codes 파일에서 읽은 유형 코드 (모양 검사를 통과한 값)
     * @return 없는 코드, 정렬됨
     */
    @Transactional(readOnly = true)
    public List<String> missing(Collection<String> codes) {
        TreeSet<String> out = new TreeSet<>();
        for (String c : codes) {
            if (!types.existsById(c)) {
                out.add(c);
            }
        }
        return List.copyOf(out);
    }

    /**
     * Re-index가 만난 모르는 유형을 등록한다 (D033 결론 6). 표시 이름 = 코드, 본문 틀 빈 값, 순서 맨 뒤, 사용.
     *
     * <p>Re-index의 색인 교체 트랜잭션 안에서 부른다. 교체가 실패하면 등록도 되돌려진다.
     *
     * @param codes {@link #missing}이 돌려준 코드
     */
    public void registerFromReindex(List<String> codes) {
        int order = types.maxSortOrder();
        for (String code : codes) {
            if (types.existsById(code)) {
                continue; // 검사와 교체 사이에 관리 화면에서 같은 코드를 만들었다
            }
            order = Math.min(order + SORT_STEP, MAX_SORT_ORDER);
            types.save(new DocumentType(code, code, "", order, true));
            log.warn("document type registered by reindex code={}", code);
        }
        types.flush();
    }

    private int nextSortOrder() {
        return Math.min(types.maxSortOrder() + SORT_STEP, MAX_SORT_ORDER);
    }

    private static String cleanName(String name) {
        String n = name == null ? null : name.strip();
        DocumentRules.checkTypeName(n);
        return n;
    }

    private static String cleanTemplate(String template) {
        String t = template == null ? "" : template.replace("\r\n", "\n");
        if (t.getBytes(StandardCharsets.UTF_8).length > DocumentRules.MAX_FILE_BYTES) {
            throw new InvalidFileValueException("body template exceeds " + DocumentRules.MAX_FILE_BYTES + " bytes");
        }
        return t;
    }

    private static int checkSortOrder(int order) {
        if (order < 0 || order > MAX_SORT_ORDER) {
            throw new InvalidFileValueException("sort order must be 0.." + MAX_SORT_ORDER);
        }
        return order;
    }

    private static boolean parseUseYn(String useYn) {
        if ("Y".equals(useYn)) return true;
        if ("N".equals(useYn)) return false;
        throw new InvalidFileValueException("useYn must be Y or N");
    }
}
