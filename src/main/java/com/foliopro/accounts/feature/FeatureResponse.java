package com.foliopro.accounts.feature;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One switch.
 *
 * @param key       stable name the web app tests, for example {@code ipo}
 * @param label     the menu name
 * @param isEnabled false hides the page for every user
 */
public record FeatureResponse(
        String key,
        String label,
        @Schema(description = "False hides the page for every user") boolean isEnabled) {

    static FeatureResponse from(FeatureFlag flag) {
        return new FeatureResponse(flag.getKey(), flag.getLabel(), flag.isEnabled());
    }
}
