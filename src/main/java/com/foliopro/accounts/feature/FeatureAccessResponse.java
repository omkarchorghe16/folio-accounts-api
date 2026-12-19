package com.foliopro.accounts.feature;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * One page and who may open it.
 *
 * @param key    stable name the web app tests, for example {@code ipo}
 * @param label  the menu name
 * @param access whether each role (ADMIN, USER) may open the page
 */
public record FeatureAccessResponse(
        String key,
        String label,
        @Schema(description = "Role name (ADMIN or USER) to whether people of that role may open the page")
        Map<String, Boolean> access) {
}
