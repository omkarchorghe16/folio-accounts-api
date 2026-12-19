package com.foliopro.accounts.common.exception;

/** See ApiExceptionHandler for the HTTP status of this error. */
public class DuplicateUsernameException extends RuntimeException {

    public DuplicateUsernameException() {
        super("An admin with this username already exists");
    }
}
