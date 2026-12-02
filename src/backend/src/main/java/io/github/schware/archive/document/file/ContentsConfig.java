package io.github.schware.archive.document.file;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

/**
 * 문서 파일 저장소 설정 (TKIK001-D018, D019).
 *
 * <p>{@code app.contents.dir}({@code ARCHIVE_CONTENTS_DIR})이 없거나 쓸 수 없으면 기동을 멈춘다.
 * bind mount가 빠진 채로 뜨면 문서가 컨테이너 안에만 써졌다가 사라지기 때문이다.
 */
@Configuration
public class ContentsConfig {

    private static final Logger log = LoggerFactory.getLogger(ContentsConfig.class);

    /**
     * @param dir 문서 저장 루트
     * @return 파일 저장소
     * @throws StorageException 루트가 없거나 쓸 수 없을 때 (기동 실패)
     */
    @Bean
    DocumentFileStore documentFileStore(@Value("${app.contents.dir}") String dir) {
        DocumentFileStore store = new DocumentFileStore(Path.of(dir));
        log.info("contents root ready dir={}", store.root());
        return store;
    }

    /**
     * @return Front Matter 읽기·쓰기
     */
    @Bean
    FrontMatterCodec frontMatterCodec() {
        return new FrontMatterCodec();
    }
}
