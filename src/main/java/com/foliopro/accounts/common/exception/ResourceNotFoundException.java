package com.foliopro.accounts.common.exception;

/** See ApiExceptionHandler for the HTTP status of this error. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException() {
        super("Not found");
    }

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
