package io.github.schware.archive.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * 감사 이벤트 (DATA-03, Tech §2.3).
 *
 * <p>추가만 한다. 애플리케이션은 수정·삭제를 제공하지 않으므로 setter가 없다. 본문·비밀값·열람 기록은 넣지 않는다.
 */
@Entity
@Table(name = "audit_events")
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private AuditEventType eventType;

    @Column(name = "actor_github_id")
    private Long actorGithubId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 16)
    private AuditTargetType targetType;

    @Column(name = "target_id", nullable = false, length = 64)
    private String targetId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    /** JPA 전용 */
    protected AuditEvent() {
    }

    /**
     * 새 감사 이벤트를 만든다. 저장은 호출한 쪽이 한다.
     *
     * @param eventType     이벤트 종류
     * @param actorGithubId 행위자 GitHub ID. 시스템 동작이면 null
     * @param targetType    대상 종류
     * @param targetId      대상 ID(문서는 UUID)
     * @param occurredAt    발생 시각(UTC)
     */
    public AuditEvent(AuditEventType eventType, Long actorGithubId, AuditTargetType targetType,
                      String targetId, Instant occurredAt) {
        this.eventType = eventType;
        this.actorGithubId = actorGithubId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.occurredAt = occurredAt;
    }

    public Long getId() {
        return id;
    }

    public AuditEventType getEventType() {
        return eventType;
    }

    public Long getActorGithubId() {
        return actorGithubId;
    }

    public AuditTargetType getTargetType() {
        return targetType;
    }

    public String getTargetId() {
        return targetId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
