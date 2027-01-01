package com.foliopro.accounts.admin.check;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/** One check of the Admin page and how its last run went. */
public record AdminCheckResponse(
        @Schema(description = "The check's name, as used in the path of PUT /api/v1/admin/checks/{check}") AdminCheck check,
        @Schema(description = "When an admin last ran it; left out when nobody did") Instant lastRunAt,
        @Schema(description = "Whether it passed that time; left out when it was never run") Boolean lastRunOk) {
}
