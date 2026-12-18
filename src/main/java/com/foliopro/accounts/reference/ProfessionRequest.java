package com.foliopro.accounts.reference;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Adds or changes a profession.
 *
 * @param name      shown in the registration form
 * @param sortOrder lower numbers first; blank puts it last
 * @param isActive  false hides it from the form; blank keeps the current value (true for a new one)
 */
public record ProfessionRequest(
        @NotBlank @Size(max = 80) String name,
        Integer sortOrder,
        Boolean isActive) {
}
