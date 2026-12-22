package com.foliopro.accounts.admin;

import com.foliopro.accounts.admin.system.AiUsageResponse;
import com.foliopro.accounts.admin.system.AiUsageService;
import com.foliopro.accounts.admin.system.SystemStatusResponse;
import com.foliopro.accounts.admin.system.SystemStatusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/admin/system")
@Tag(name = "Admin system status", description = "Health and performance of the services. Needs an admin token.")
public class AdminSystemController {
    private final SystemStatusService systemStatusService;
    private final AiUsageService aiUsageService;

    public AdminSystemController(SystemStatusService systemStatusService, AiUsageService aiUsageService) {
        this.systemStatusService = systemStatusService;
        this.aiUsageService = aiUsageService;
    }

    @GetMapping("/status")
    @Operation(summary = "Health, performance and usage of the system",
            description = "Each service's health (UP or DOWN and the time it took), its last five minutes from Prometheus "
                    + "(when it is set), and the accounts database in numbers. A service that is away shows as DOWN.")
    public SystemStatusResponse status() {
        return systemStatusService.status();
    }

    @GetMapping("/ai")
    @Operation(summary = "How the AI analyses are doing",
            description = "From Prometheus, over range 1h, 6h, 24h (default), 7d or 30d: requests, the share that gave an answer, "
                    + "median and 95th percentile time, rate limits, fallbacks to the second provider, the wait for a free slot and the "
                    + "whole-analysis time by kind. Every value is null when there is no data; prometheusAvailable is false when "
                    + "Prometheus is not set or does not answer.")
    public AiUsageResponse ai(@RequestParam(defaultValue = "24h") String range) {
        try {
            return aiUsageService.usage(AiUsageService.Range.of(range));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
        }
    }
}
