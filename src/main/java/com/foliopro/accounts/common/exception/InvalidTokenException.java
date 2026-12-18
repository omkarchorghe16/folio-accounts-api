package com.foliopro.accounts.common.exception;

/** See ApiExceptionHandler for the HTTP status of this error. */
public class InvalidTokenException extends RuntimeException {

    public InvalidTokenException() {
        super("The token is missing, expired or not valid");
    }

    public InvalidTokenException(String message) {
        super(message);
    }
}
