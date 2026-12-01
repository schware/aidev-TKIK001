package io.github.schware.archive.user;

/** 계정 상태 (DATA-01, AUTH-04). {@code DISABLED} 계정은 기존 세션도 접근할 수 없다. */
public enum AccountStatus {
    ACTIVE,
    DISABLED
}
