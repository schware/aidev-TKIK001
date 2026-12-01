package io.github.schware.archive.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * 사용자 (DATA-01, Tech §2.1). 행은 bootstrap으로 만든 소유자 하나다(AUTH-05).
 *
 * <p>권한 키는 바뀌지 않는 GitHub 숫자 ID다. 로그인명({@code login})은 바뀔 수 있어 표시용으로만 쓴다(AUTH-01).
 * 이 테이블은 파일에서 다시 만들 수 없으므로 DB 백업 대상이다(ARC-02, DATA-05).
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @Column(name = "github_id", nullable = false)
    private Long githubId;

    @Column(name = "login", length = 100)
    private String login;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 16)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private AccountStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** JPA 전용 */
    protected User() {
    }

    /**
     * 새 사용자를 만든다. 저장은 호출한 쪽이 한다.
     *
     * @param githubId GitHub 숫자 ID
     * @param login    GitHub 로그인명. 없으면 null
     * @param role     역할
     * @param status   계정 상태
     * @param now      생성 시각(UTC)
     */
    public User(long githubId, String login, Role role, AccountStatus status, Instant now) {
        this.githubId = githubId;
        this.login = login;
        this.role = role;
        this.status = status;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * 계정이 서비스 데이터에 접근할 수 있는 상태인지 알려 준다(AUTH-04).
     *
     * @return 상태가 {@code ACTIVE}이면 true
     */
    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    /**
     * 표시용 GitHub 로그인명을 바꾼다. 역할과 상태는 바꾸지 않는다(AUTH-01, AUTH-05).
     *
     * @param newLogin GitHub가 준 현재 로그인명. null이면 바꾸지 않는다
     * @param now      변경 시각(UTC)
     * @return 값이 실제로 바뀌었으면 true
     */
    public boolean updateLogin(String newLogin, Instant now) {
        if (newLogin == null || newLogin.equals(login)) {
            return false;
        }
        this.login = newLogin;
        this.updatedAt = now;
        return true;
    }

    public Long getGithubId() {
        return githubId;
    }

    public String getLogin() {
        return login;
    }

    public Role getRole() {
        return role;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
