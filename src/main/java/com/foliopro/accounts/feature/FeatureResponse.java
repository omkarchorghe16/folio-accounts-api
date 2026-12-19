package com.foliopro.accounts.feature;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One page, as the signed-in person's role sees it.
 *
 * @param key          stable name the web app tests, for example {@code ipo}
 * @param label        the menu name
 * @param isEnabled    false hides the page for people of this role
 * @param usEnabled    false hides the US part of the page; true as well for a page that has no US part
 * @param indiaEnabled false hides the India part of the page; true as well for a page that has no India part
 * @param markets      the markets the page has (US, INDIA); empty when it has none. A page whose markets are all off is closed
 */
public record FeatureResponse(
        String key,
        String label,
        @Schema(description = "False hides the page for the caller's role") boolean isEnabled,
        @Schema(description = "False hides the US part of the page for the caller's role") boolean usEnabled,
        @Schema(description = "False hides the India part of the page for the caller's role") boolean indiaEnabled,
        @Schema(description = "The markets the page has, US and INDIA; empty when it has none") java.util.List<String> markets) {
}
