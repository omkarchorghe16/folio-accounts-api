package com.foliopro.accounts.session;

/** What the activity log records about an account's sign in. */
public enum ActivityEvent {
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    LOGIN_BLOCKED,
    LOGOUT,
    SESSION_ENDED,
    PASSWORD_CHANGED,
    PASSWORD_CHANGE_FAILED,
    PROFILE_UPDATED,
    ACCOUNT_DELETED,
    PASSWORD_RESET_REQUESTED,
    PASSWORD_RESET,
    EMAIL_CHANGE_REQUESTED,
    EMAIL_CHANGED,
    RECOVERY_CODE_CREATED,
    PASSWORD_RESET_BY_ADMIN,
    ACCOUNT_UNLOCKED
}
