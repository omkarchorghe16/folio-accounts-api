package com.foliopro.accounts.common.exception;

/** See ApiExceptionHandler for the HTTP status of this error. */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException() {
        super("This action needs an administrator");
    }

    public ForbiddenException(String message) {
        super(message);
    }
}
