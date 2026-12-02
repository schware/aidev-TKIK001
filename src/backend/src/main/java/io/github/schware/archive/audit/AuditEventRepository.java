package io.github.schware.archive.audit;

import org.springframework.data.jpa.repository.JpaRepository;

/** 감사 이벤트 저장소 (DATA-03). 추가만 한다. 수정·삭제하는 메서드를 쓰지 않는다. */
public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
}
