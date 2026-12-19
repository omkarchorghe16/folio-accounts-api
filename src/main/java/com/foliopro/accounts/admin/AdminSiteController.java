package com.foliopro.accounts.admin;

import com.foliopro.accounts.site.SiteService;
import com.foliopro.accounts.site.SiteSettings;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/site")
@Tag(name = "Admin site", description = "Edit the company details and app store links of the About page. Needs an admin token.")
public class AdminSiteController {

    private final SiteService siteService;

    public AdminSiteController(SiteService siteService) {
        this.siteService = siteService;
    }

    @PutMapping
    @Operation(summary = "Save the company details and store links",
            description = "Saves all eight values; an empty or missing one is cleared. 400 for a bad email, phone or link.")
    public SiteSettings save(@Valid @RequestBody SiteSettings request) {
        return siteService.save(request);
    }
}
