package io.github.schware.archive.auth;

import org.springframework.jdbc.core.JdbcTemplate;

/** 테스트 사이에 사용자 테이블을 원하는 상태로 맞춘다. */
final class AuthTestSupport {

    static final long OWNER_ID = 1001L;
    static final long STRANGER_ID = 2002L;

    private AuthTestSupport() {
    }

    static void resetUsers(JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM audit_events");
        jdbc.update("DELETE FROM documents");
        jdbc.update("DELETE FROM users");
    }

    static void insertUser(JdbcTemplate jdbc, long githubId, String status) {
        jdbc.update("INSERT INTO users (github_id, login, role, status, created_at, updated_at) "
                + "VALUES (?, 'owner-old', 'ADMIN', ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))", githubId, status);
    }

    static int countUsers(JdbcTemplate jdbc) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        return n == null ? 0 : n;
    }

    static String statusOf(JdbcTemplate jdbc, long githubId) {
        return jdbc.queryForObject("SELECT status FROM users WHERE github_id = ?", String.class, githubId);
    }
}
