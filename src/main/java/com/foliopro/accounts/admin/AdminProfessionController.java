package com.foliopro.accounts.admin;

import com.foliopro.accounts.reference.ProfessionRequest;
import com.foliopro.accounts.reference.ProfessionResponse;
import com.foliopro.accounts.reference.ProfessionService;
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
@RequestMapping("/api/v1/admin/professions")
@Tag(name = "Admin professions", description = "The professions of the registration form. Needs an admin token.")
public class AdminProfessionController {

    private final ProfessionService professionService;

    public AdminProfessionController(ProfessionService professionService) {
        this.professionService = professionService;
    }

    @GetMapping
    @Operation(summary = "List all professions, including hidden ones",
            description = "For the admin's list. The registration form uses GET /api/v1/registration/options, which "
                    + "leaves the hidden ones out.")
    public List<ProfessionResponse> listProfessions() {
        return professionService.listProfessions();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a profession", description = "400 when the name already exists.")
    public ProfessionResponse createProfession(@Valid @RequestBody ProfessionRequest request) {
        return professionService.createProfession(request);
    }

    @PutMapping("/{professionId}")
    @Operation(summary = "Rename, reorder, hide or show a profession",
            description = "Accounts that chose a hidden profession keep it. 404 for an unknown id.")
    public ProfessionResponse replaceProfession(@PathVariable Long professionId,
            @Valid @RequestBody ProfessionRequest request) {
        return professionService.updateProfession(professionId, request);
    }
}
