package io.github.schware.archive.document;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 공개 문서의 Tag 모아보기 API (비로그인, TKIK001-D024). */
@RestController
public class PublicTagsController {

    private final PublicDocumentService service;

    /**
     * @param service 공개 문서 읽기
     */
    public PublicTagsController(PublicDocumentService service) {
        this.service = service;
    }

    /**
     * 공개 문서의 Tag별 문서 수.
     *
     * @return 많은 순. 비공개 문서의 Tag는 세지 않는다(SRCH-02, T-10)
     */
    @GetMapping("/api/public/tags")
    public List<TagCounts.TagCount> tags() {
        return service.tags();
    }
}
