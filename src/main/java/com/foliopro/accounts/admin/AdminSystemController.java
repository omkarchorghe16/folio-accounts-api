package com.foliopro.accounts.admin;

import com.foliopro.accounts.admin.system.SystemStatusResponse;
import com.foliopro.accounts.admin.system.SystemStatusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/system")
@Tag(name = "Admin system status", description = "Health and performance of the services. Needs an admin token.")
public class AdminSystemController {
    private final SystemStatusService systemStatusService;

    public AdminSystemController(SystemStatusService systemStatusService) {
        this.systemStatusService = systemStatusService;
    }

    @GetMapping("/status")
    @Operation(summary = "Health, performance and usage of the system",
            description = "Each service's health (UP or DOWN and the time it took), its last five minutes from Prometheus "
                    + "(when it is set), and the accounts database in numbers. A service that is away shows as DOWN.")
    public SystemStatusResponse status() {
        return systemStatusService.status();
    }
}
