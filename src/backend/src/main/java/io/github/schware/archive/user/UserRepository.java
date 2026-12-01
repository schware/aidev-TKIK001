package io.github.schware.archive.user;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 사용자 저장소 (DATA-01). 키는 GitHub 숫자 ID다(AUTH-01).
 */
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * 주어진 역할과 상태를 가진 사용자가 있는지 확인한다.
     *
     * @param role   역할
     * @param status 계정 상태
     * @return 한 명 이상 있으면 true
     */
    boolean existsByRoleAndStatus(Role role, AccountStatus status);
}
