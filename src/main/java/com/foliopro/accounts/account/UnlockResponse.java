package com.foliopro.accounts.account;

/** {@code wasLocked} is false when the sign in was not locked: nothing had to be opened. */
public record UnlockResponse(boolean wasLocked) {
}
