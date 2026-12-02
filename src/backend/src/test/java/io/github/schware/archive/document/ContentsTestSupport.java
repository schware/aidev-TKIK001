package io.github.schware.archive.document;

import io.github.schware.archive.TestcontainersConfiguration;
import io.github.schware.archive.document.file.FrontMatter;
import io.github.schware.archive.document.file.FrontMatterCodec;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** 테스트용 문서 파일을 만들고 지운다. 루트는 {@link TestcontainersConfiguration#CONTENTS}. */
final class ContentsTestSupport {

    static final Path ROOT = TestcontainersConfiguration.CONTENTS;

    private ContentsTestSupport() {
    }

    /** 루트 아래를 모두 지우고 하위 폴더만 다시 만든다. */
    static void clean() {
        try {
            if (Files.exists(ROOT)) {
                try (Stream<Path> paths = Files.walk(ROOT)) {
                    for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) {
                        if (!p.equals(ROOT)) {
                            Files.delete(p);
                        }
                    }
                }
            }
            for (String d : new String[]{"private", "public", ".archive"}) {
                Files.createDirectories(ROOT.resolve(d));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** DB 행과 같은 내용의 문서 파일을 쓴다. */
    static void writeFile(String relativePath, String uuid, long owner, String scope, String title, String type,
                          List<String> tags, Instant created, String body) {
        String text = new FrontMatterCodec().write(new FrontMatter(uuid, title, type, scope, String.valueOf(owner),
                "summary of " + title, tags, created, created), body);
        try {
            Path p = ROOT.resolve(relativePath);
            Files.createDirectories(p.getParent());
            Files.writeString(p, text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String read(String relativePath) {
        try {
            return Files.readString(ROOT.resolve(relativePath));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static boolean exists(String relativePath) {
        return Files.isRegularFile(ROOT.resolve(relativePath));
    }
}
