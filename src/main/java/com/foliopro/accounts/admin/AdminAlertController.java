package com.foliopro.accounts.admin;

import com.foliopro.accounts.admin.alert.AlertService;
import com.foliopro.accounts.admin.alert.AlertsResponse;
import com.foliopro.accounts.auth.AuthInterceptor;
import com.foliopro.accounts.common.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/alerts")
@Tag(name = "Admin alerts", description = "What went wrong in the last seven days. Needs an admin token.")
public class AdminAlertController {
    private final AlertService alertService;

    public AdminAlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    @Operation(summary = "The alerts of the last seven days",
            description = "Those going on first (endedAt is null), then newest first. unread counts the ones that started after this admin "
                    + "last called POST /seen. available is false when Prometheus is not set or does not answer.")
    public AlertsResponse alerts(@Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user) {
        return alertService.alerts(user.accountId());
    }

    @PostMapping("/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark every alert as seen by this admin",
            description = "Everything that has started by now no longer counts as unread for this admin; other "
                    + "admins keep their own count.")
    public void seen(@Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user) {
        alertService.markSeen(user.accountId());
    }
}
