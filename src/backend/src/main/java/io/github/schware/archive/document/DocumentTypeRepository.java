package io.github.schware.archive.document;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/** 문서 유형 공통코드 저장소 (TKIK001-D033). 지우는 메서드는 쓰지 않는다(결론 2). */
public interface DocumentTypeRepository extends JpaRepository<DocumentType, String> {

    /**
     * 모든 유형 (사용 중지 포함).
     *
     * @return {@code sort_order}, {@code code} 순서
     */
    List<DocumentType> findAllByOrderBySortOrderAscCodeAsc();

    /**
     * @return 가장 큰 {@code sort_order}. 유형이 없으면 0
     */
    @Query("SELECT COALESCE(MAX(t.sortOrder), 0) FROM DocumentType t")
    int maxSortOrder();
}
