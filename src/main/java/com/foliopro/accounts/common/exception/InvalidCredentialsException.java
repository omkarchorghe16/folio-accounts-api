package com.foliopro.accounts.common.exception;

/** See ApiExceptionHandler for the HTTP status of this error. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Email or password is not correct");
    }

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
