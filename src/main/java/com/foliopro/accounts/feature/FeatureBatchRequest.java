package com.foliopro.accounts.feature;

import com.foliopro.accounts.common.security.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Several switches changed together, so the Admin page can save what the admin ticked and unticked with one Submit.
 *
 * @param changes the switches to change; a switch that is not named keeps its value
 */
public record FeatureBatchRequest(@NotEmpty @Valid List<Change> changes) {

    /**
     * One page of one role. Only the switches that are present (not null) are changed.
     *
     * @param key          the page, for example {@code ipo}
     * @param role         ADMIN or USER
     * @param isEnabled    whether the role may open the page
     * @param usEnabled    whether the role may use the US part of the page (only for a page that has one)
     * @param indiaEnabled whether the role may use the India part of the page (only for a page that has one)
     */
    public record Change(
            @NotBlank String key,
            @NotNull Role role,
            @Schema(description = "Page switch; leave out to keep it") Boolean isEnabled,
            @Schema(description = "US market switch; leave out to keep it") Boolean usEnabled,
            @Schema(description = "India market switch; leave out to keep it") Boolean indiaEnabled) {

        /** True when the change names at least one switch. */
        public boolean changesSomething() {
            return isEnabled != null || usEnabled != null || indiaEnabled != null;
        }
    }
}
