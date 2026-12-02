package io.github.schware.archive.document.file;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 파일 저장소의 경로 방어와 원자적 쓰기 (T-13, STO-01, STO-05, SEC-05). DB 없이 돈다. */
@Tag("security")
class DocumentFileStoreTest {

    static final String UUID = "3f2a9c1b-0000-4000-8000-000000000001";
    static final String PATH = "private/1001/20261204-" + UUID + ".md";

    @TempDir
    Path root;
    @TempDir
    Path outside;
    DocumentFileStore store;

    @BeforeEach
    void setUp() {
        store = new DocumentFileStore(root);
    }

    @Test
    void createsSubdirectoriesAndWritesAtomically() throws IOException {
        store.write(PATH, "hello", s -> assertThat(s).isEqualTo("hello"));

        assertThat(Files.readString(root.resolve(PATH))).isEqualTo("hello");
        assertThat(store.read(PATH)).isEqualTo("hello");
        assertThat(root.resolve("public")).isDirectory();
        assertThat(root.resolve(".archive")).isDirectory();
        assertThat(tempFiles()).isZero();
    }

    @Test
    void failedVerificationLeavesOldFileAndNoTempFile() throws IOException {
        store.write(PATH, "old", s -> { });
        assertThatThrownBy(() -> store.write(PATH, "new", s -> {
            throw new StorageException("round-trip failed");
        })).isInstanceOf(StorageException.class);

        assertThat(Files.readString(root.resolve(PATH))).isEqualTo("old");
        assertThat(tempFiles()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "../escape.md",
            "private/1001/../../../etc/passwd",
            "/etc/passwd",
            "private/1001/%2e%2e/20261204-" + UUID + ".md",
            "private/abc/20261204-" + UUID + ".md",
            "private/1001/20261204-" + UUID + ".md/../x.md",
            "public/../private/1001/20261204-" + UUID + ".md",
            ".archive/20261204-" + UUID + ".md",
            "public/20261204-" + UUID + ".txt",
            "public\\20261204-" + UUID + ".md",
            "public/20261204-3F2A9C1B-0000-4000-8000-000000000001.md",
            ""
    })
    void t13_pathsOutsideTheAllowedShapeAreRejected(String path) {
        assertThatThrownBy(() -> store.write(path, "x", s -> { })).isInstanceOf(StorageException.class);
        assertThatThrownBy(() -> store.read(path)).isInstanceOf(StorageException.class);
        assertThat(Files.exists(outside.resolve("escape.md"))).isFalse();
    }

    @Test
    void t13_symlinkedDirectoryIsRejected() throws IOException {
        Files.createSymbolicLink(root.resolve("private/1001"), outside);

        assertThatThrownBy(() -> store.write(PATH, "x", s -> { })).isInstanceOf(StorageException.class)
                .hasMessageContaining("symlink");
        try (Stream<Path> files = Files.list(outside)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void t13_symlinkedFileIsNotRead() throws IOException {
        Path secret = Files.writeString(outside.resolve("secret.md"), "secret");
        Files.createDirectories(root.resolve("private/1001"));
        Files.createSymbolicLink(root.resolve(PATH), secret);

        assertThatThrownBy(() -> store.read(PATH)).isInstanceOf(StorageException.class);
    }

    @Test
    void t13_symlinkedSubdirectoryAtStartupIsRejected() throws IOException {
        Path other = Files.createDirectory(outside.resolve("root2"));
        Files.createSymbolicLink(other.resolve("public"), outside);

        assertThatThrownBy(() -> new DocumentFileStore(other)).isInstanceOf(StorageException.class);
    }

    @Test
    void missingRootFailsStartup() {
        assertThatThrownBy(() -> new DocumentFileStore(outside.resolve("missing")))
                .isInstanceOf(StorageException.class);
    }

    @Test
    void archiveMoveAndBack() throws IOException {
        store.write(PATH, "x", s -> { });
        String archived = DocumentFileStore.archivePathOf(PATH);

        store.move(PATH, archived);
        assertThat(root.resolve(".archive/" + PATH)).hasContent("x");
        assertThat(store.exists(PATH)).isFalse();

        store.move(archived, PATH);
        assertThat(store.exists(PATH)).isTrue();
        assertThatThrownBy(() -> store.move(PATH, "../x.md")).isInstanceOf(StorageException.class);
    }

    @Test
    void nonUtf8FileIsRejected() throws IOException {
        Files.createDirectories(root.resolve("private/1001"));
        Files.write(root.resolve(PATH), new byte[]{(byte) 0xC7, (byte) 0xD1}); // CP949 '한'

        assertThatThrownBy(() -> store.read(PATH)).isInstanceOf(StorageException.class)
                .hasMessageContaining("UTF-8");
    }

    private long tempFiles() throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(p -> p.getFileName().toString().startsWith(".tmp-")).count();
        }
    }
}
