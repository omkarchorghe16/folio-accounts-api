package com.foliopro.accounts.account;

import com.foliopro.accounts.common.security.LoginAttemptLimiter;
import com.foliopro.accounts.identity.Account;

import java.util.List;

/** The names under which wrong tries are counted for one account (see the limiter calls in the sign in and recovery code). */
final class UnlockKeys {
    private UnlockKeys() {
    }

    static List<String> of(Account account) {
        return List.of(account.getEmail(), "code:" + account.getEmail(), "password:" + account.getId());
    }

    static boolean anyLocked(LoginAttemptLimiter limiter, Account account) {
        return of(account).stream().anyMatch(limiter::isLocked);
    }
}
