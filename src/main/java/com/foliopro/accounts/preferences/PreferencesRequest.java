package com.foliopro.accounts.preferences;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * The Settings choices. {@code startPage} is a page key such as {@code sectors} (empty or missing: the app's own start
 * page); {@code defaultMarket} is US or INDIA.
 */
public record PreferencesRequest(
        String startPage,
        @NotNull @Pattern(regexp = "US|INDIA", message = "must be US or INDIA") String defaultMarket,
        @NotNull Boolean hideAmounts) {
}
