package com.foliopro.accounts.reference;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Adds or changes an industry of the investment focus list.
 *
 * @param sectorId the sector it belongs to; ignored when changing one
 * @param name     shown in the registration form
 * @param isActive false hides it from the form; blank keeps the current value (true for a new one)
 */
public record IndustryRequest(
        @NotNull Long sectorId,
        @NotBlank @Size(max = 100) String name,
        Boolean isActive) {
}
