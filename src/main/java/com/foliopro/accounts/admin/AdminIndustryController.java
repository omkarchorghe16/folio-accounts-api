package com.foliopro.accounts.admin;

import com.foliopro.accounts.reference.IndustryRequest;
import com.foliopro.accounts.reference.IndustryResponse;
import com.foliopro.accounts.reference.IndustryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/industries")
@Tag(name = "Admin industries", description = "The industries of the investment focus list. Needs an admin token.")
public class AdminIndustryController {

    private final IndustryService industryService;

    public AdminIndustryController(IndustryService industryService) {
        this.industryService = industryService;
    }

    @GetMapping
    @Operation(summary = "List all industries, including hidden ones",
            description = "For the admin's list. The registration form uses GET /api/v1/registration/options, which "
                    + "leaves the hidden ones out.")
    public List<IndustryResponse> listIndustries() {
        return industryService.listIndustries();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an industry to a sector", description = "404 for an unknown sector; 400 for a duplicate.")
    public IndustryResponse createIndustry(@Valid @RequestBody IndustryRequest request) {
        return industryService.createIndustry(request);
    }

    @PutMapping("/{industryId}")
    @Operation(summary = "Rename, hide or show an industry",
            description = "The sector cannot be changed. Accounts that chose a hidden industry keep it.")
    public IndustryResponse replaceIndustry(@PathVariable Long industryId,
            @Valid @RequestBody IndustryRequest request) {
        return industryService.updateIndustry(industryId, request);
    }
}
