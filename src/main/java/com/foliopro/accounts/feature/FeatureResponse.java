package com.foliopro.accounts.feature;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One page, as the signed-in person's role sees it.
 *
 * @param key       stable name the web app tests, for example {@code ipo}
 * @param label     the menu name
 * @param isEnabled false hides the page for people of this role
 */
public record FeatureResponse(
        String key,
        String label,
        @Schema(description = "False hides the page for the caller's role") boolean isEnabled) {
}
