package com.foliopro.accounts.feature;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/**
 * One page and who may open it in the app that was asked for.
 *
 * @param key     stable name the web app tests, for example {@code ipo}
 * @param label   the menu name
 * @param access  whether each role (ADMIN, USER) may open the page
 * @param markets the markets the page has (US, INDIA); empty when it has none
 * @param marketAccess for each market of the page, whether each role may use it
 */
public record FeatureAccessResponse(
        String key,
        String label,
        @Schema(description = "Role name (ADMIN or USER) to whether people of that role may open the page")
        Map<String, Boolean> access,
        @Schema(description = "The markets the page has, US and INDIA; empty when it has none")
        List<String> markets,
        @Schema(description = "Market (US or INDIA) to role (ADMIN or USER) to whether that role may use that market on the page")
        Map<String, Map<String, Boolean>> marketAccess) {
}
