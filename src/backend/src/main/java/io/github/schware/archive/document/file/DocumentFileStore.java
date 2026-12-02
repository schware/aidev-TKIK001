package io.github.schware.archive.document.file;

import io.github.schware.archive.document.DocumentRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * 문서 Markdown 파일을 허용 루트 안에서만 읽고 쓴다 (STO-01, STO-05, DOC-01, DOC-02, SEC-05, TKIK001-D018).
 *
 * <p>허용 루트는 {@code ARCHIVE_CONTENTS_DIR}(컨테이너 안 {@code /data/contents})이고, 그 아래 {@code private/},
 * {@code public/}, {@code .archive/}만 쓴다. 상대 경로는 정해진 모양만 받는다. 경로의 어느 부분이든 symlink면 거부한다.
 *
 * <p>쓰기는 같은 디렉터리의 임시 파일 → 검증 콜백(재파싱) → {@code ATOMIC_MOVE} 순서다. 원자적 이동이 안 되면
 * 덮어쓰기로 바꾸지 않고 {@link StorageException}을 던진다(STO-01 4단계).
 */
public class DocumentFileStore {

    private static final Logger log = LoggerFactory.getLogger(DocumentFileStore.class);

    private static final String UUID = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    /** DB에 저장하는 활성 문서 상대 경로 (DOC-01, DOC-02) */
    private static final Pattern ACTIVE_PATH =
            Pattern.compile("(private/[1-9][0-9]{0,18}|public)/[0-9]{8}-" + UUID + "\\.md");
    /** 보관 경로: {@code .archive/} + 활성 경로 (STO-05) */
    private static final String ARCHIVE_DIR = ".archive/";

    private final Path root;

    /**
     * @param root 허용 루트. 이미 있는 디렉터리여야 하고 symlink가 아니어야 한다
     * @throws StorageException 루트가 없거나, 디렉터리가 아니거나, 쓸 수 없을 때
     */
    public DocumentFileStore(Path root) {
        Path abs = root.toAbsolutePath().normalize();
        if (!Files.isDirectory(abs, LinkOption.NOFOLLOW_LINKS)) {
            throw new StorageException("contents root does not exist or is not a directory: " + abs);
        }
        if (!Files.isWritable(abs)) {
            throw new StorageException("contents root is not writable: " + abs);
        }
        this.root = abs;
        for (String dir : new String[]{"private", "public", ".archive"}) {
            Path sub = abs.resolve(dir);
            try {
                if (Files.isSymbolicLink(sub)) {
                    throw new StorageException("contents subdirectory must not be a symlink: " + dir);
                }
                Files.createDirectories(sub);
            } catch (IOException e) {
                throw new StorageException("cannot prepare contents subdirectory: " + dir, e);
            }
        }
    }

    /**
     * @return 허용 루트 (절대 경로)
     */
    public Path root() {
        return root;
    }

    /**
     * 활성 문서 상대 경로가 정해진 모양인지 본다.
     *
     * @param relativePath 예: {@code private/1001/20261204-<uuid>.md}
     * @return 맞으면 true
     */
    public static boolean isActivePath(String relativePath) {
        return relativePath != null && ACTIVE_PATH.matcher(relativePath).matches();
    }

    /**
     * 활성 문서의 보관 경로를 돌려준다.
     *
     * @param activePath 활성 문서 상대 경로
     * @return {@code .archive/} + activePath
     */
    public static String archivePathOf(String activePath) {
        requireActive(activePath);
        return ARCHIVE_DIR + activePath;
    }

    /**
     * 파일을 원자적으로 쓴다. 이미 있으면 바꾼다.
     *
     * @param relativePath 활성 문서 상대 경로
     * @param content      파일 내용 (UTF-8). {@value DocumentRules#MAX_FILE_BYTES} 바이트 이하
     * @param verify       임시 파일에서 다시 읽은 내용을 받아 검사한다. 예외를 던지면 쓰기를 취소한다(STO-01 3단계)
     * @throws StorageException 경로·크기·파일시스템 오류, 원자적 이동 불가
     */
    public void write(String relativePath, String content, Consumer<String> verify) {
        requireActive(relativePath);
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > DocumentRules.MAX_FILE_BYTES) {
            throw new StorageException("document exceeds " + DocumentRules.MAX_FILE_BYTES + " bytes");
        }
        Path target = resolveSafe(relativePath);
        Path dir = target.getParent();
        Path tmp = null;
        try {
            createDirectoriesSafe(dir);
            tmp = Files.createTempFile(dir, ".tmp-", ".md");
            try (FileChannel ch = FileChannel.open(tmp, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                ch.write(ByteBuffer.wrap(bytes));
                ch.force(true);
            }
            verify.accept(decode(Files.readAllBytes(tmp)));
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE);
            tmp = null;
        } catch (AtomicMoveNotSupportedException e) {
            throw new StorageException("atomic move is not supported in contents directory", e);
        } catch (IOException e) {
            throw new StorageException("cannot write document file", e);
        } finally {
            deleteQuietly(tmp);
        }
    }

    /**
     * 파일을 읽는다.
     *
     * @param relativePath 활성 문서 상대 경로
     * @return 파일 내용
     * @throws StorageException 경로 오류, 파일 없음, 크기 초과, UTF-8이 아님
     */
    public String read(String relativePath) {
        requireActive(relativePath);
        Path file = resolveSafe(relativePath);
        try {
            if (Files.size(file) > DocumentRules.MAX_FILE_BYTES) {
                throw new StorageException("document file exceeds " + DocumentRules.MAX_FILE_BYTES + " bytes");
            }
            return decode(Files.readAllBytes(file));
        } catch (NoSuchFileException e) {
            throw new StorageException("document file is missing", e);
        } catch (IOException e) {
            throw new StorageException("cannot read document file", e);
        }
    }

    /**
     * 파일을 같은 루트 안의 다른 경로로 원자적으로 옮긴다. 대상이 이미 있으면 실패한다.
     *
     * @param fromRelative 원래 상대 경로 (활성 또는 보관 경로)
     * @param toRelative   새 상대 경로 (활성 또는 보관 경로)
     * @throws StorageException 경로 오류, 원본 없음, 대상 있음, 원자적 이동 불가
     */
    public void move(String fromRelative, String toRelative) {
        Path from = resolveSafe(requireKnown(fromRelative));
        Path to = resolveSafe(requireKnown(toRelative));
        try {
            createDirectoriesSafe(to.getParent());
            if (Files.exists(to, LinkOption.NOFOLLOW_LINKS)) {
                throw new FileAlreadyExistsException(toRelative);
            }
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            throw new StorageException("atomic move is not supported in contents directory", e);
        } catch (IOException e) {
            throw new StorageException("cannot move document file", e);
        }
    }

    /**
     * 파일이 있는지 본다.
     *
     * @param relativePath 활성 또는 보관 상대 경로
     * @return 일반 파일로 있으면 true
     */
    public boolean exists(String relativePath) {
        return Files.isRegularFile(resolveSafe(requireKnown(relativePath)), LinkOption.NOFOLLOW_LINKS);
    }

    private static void requireActive(String relativePath) {
        if (!isActivePath(relativePath)) {
            throw new StorageException("document path is not allowed");
        }
    }

    private static String requireKnown(String relativePath) {
        if (isActivePath(relativePath)) {
            return relativePath;
        }
        if (relativePath != null && relativePath.startsWith(ARCHIVE_DIR)
                && isActivePath(relativePath.substring(ARCHIVE_DIR.length()))) {
            return relativePath;
        }
        throw new StorageException("document path is not allowed");
    }

    /** 루트 밖으로 나가거나 경로 중간에 symlink가 있으면 거부한다 (SEC-05, T-13). */
    private Path resolveSafe(String relativePath) {
        Path p = root.resolve(relativePath).normalize();
        if (!p.startsWith(root) || p.equals(root)) {
            throw new StorageException("document path escapes contents root");
        }
        Path cur = root;
        for (Path part : root.relativize(p)) {
            cur = cur.resolve(part);
            if (Files.isSymbolicLink(cur)) {
                throw new StorageException("document path contains a symlink");
            }
        }
        return p;
    }

    private void createDirectoriesSafe(Path dir) throws IOException {
        Files.createDirectories(dir);
        resolveSafe(root.relativize(dir).toString() + "/x");
    }

    private static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            throw new StorageException("document file is not valid UTF-8", e);
        }
    }

    private static void deleteQuietly(Path tmp) {
        if (tmp == null) {
            return;
        }
        try {
            Files.deleteIfExists(tmp);
        } catch (IOException e) {
            log.warn("temporary document file was not deleted file={}", tmp.getFileName());
        }
    }
}
