package com.foliopro.accounts.common.exception;

import java.util.Map;

/** A request that passed the field checks but breaks a rule of the service; the details name the fields. */
public class InvalidRegistrationException extends RuntimeException {
    private final transient Map<String, String> details;

    public InvalidRegistrationException(Map<String, String> details) {
        super("Registration is not valid");
        this.details = Map.copyOf(details);
    }

    public Map<String, String> getDetails() {
        return details;
    }
}
