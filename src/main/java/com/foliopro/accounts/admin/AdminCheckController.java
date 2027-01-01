package com.foliopro.accounts.admin;

import com.foliopro.accounts.admin.check.AdminCheck;
import com.foliopro.accounts.admin.check.AdminCheckResponse;
import com.foliopro.accounts.admin.check.AdminCheckService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/checks")
@Tag(name = "Admin checks", description = "When each health and service check of the Admin page last ran. Needs an admin token.")
public class AdminCheckController {
    private final AdminCheckService checkService;

    public AdminCheckController(AdminCheckService checkService) {
        this.checkService = checkService;
    }

    public record CheckRunRequest(@NotNull @Schema(description = "Whether the service answered without an error") Boolean passed) {
    }

    @GetMapping
    @Operation(summary = "Every check and how its last run went",
            description = "One entry per check, in a fixed order. lastRunAt and lastRunOk are left out for a check that nobody ran yet.")
    public List<AdminCheckResponse> checks() {
        return checkService.listChecks();
    }

    @PutMapping("/{check}")
    @Operation(summary = "Save that a check was run just now",
            description = "The web app calls the service itself and then reports here whether it answered. The time is this "
                    + "service's own, and it replaces the run saved before. This call does not run the check.")
    public AdminCheckResponse saveRun(@PathVariable AdminCheck check, @Valid @RequestBody CheckRunRequest request) {
        return checkService.saveRun(check, request.passed());
    }
}
