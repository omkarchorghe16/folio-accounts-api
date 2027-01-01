package com.foliopro.accounts.admin;

import com.foliopro.accounts.account.AdminCreateRequest;
import com.foliopro.accounts.account.AdminManagementService;
import com.foliopro.accounts.account.AdminPasswordRequest;
import com.foliopro.accounts.account.AdminResponse;
import com.foliopro.accounts.account.AdminUpdateRequest;
import com.foliopro.accounts.auth.AuthInterceptor;
import com.foliopro.accounts.common.security.AuthenticatedUser;
import com.foliopro.accounts.session.ClientInfo;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/admins")
@Tag(name = "Admin admins", description = "The admin accounts. Needs an admin token.")
public class AdminUserController {

    private final AdminManagementService adminManagementService;

    public AdminUserController(AdminManagementService adminManagementService) {
        this.adminManagementService = adminManagementService;
    }

    @GetMapping
    @Operation(summary = "List the admin accounts",
            description = "Every admin with the username, name, email and status, including those that are switched "
                    + "off.")
    public List<AdminResponse> listAdmins() {
        return adminManagementService.listAdmins();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an admin",
            description = "Without a password the new admin gets an email with their username and a link (24 hours) to choose "
                    + "their own password; with one, nothing is sent. 409 when the username or email is taken. Birth date and country start as placeholders.")
    public AdminResponse createAdmin(@Valid @RequestBody AdminCreateRequest request) {
        return adminManagementService.createAdmin(request);
    }

    @PostMapping("/{adminId}/invite")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Send the admin's invitation again",
            description = "Emails a fresh link to choose a password; the earlier link stops working. 404 for an id that is not an admin.")
    public void resendInvite(@PathVariable Long adminId) {
        adminManagementService.resendInvite(adminId);
    }

    @PostMapping("/{adminId}/disable")
    @Operation(summary = "Switch an admin off",
            description = "The account is kept but cannot sign in, and every sign-in of it ends. 400 on the field admin for your "
                    + "own account and for the last active admin; 404 for an id that is not an active admin.")
    public AdminResponse disable(@PathVariable Long adminId,
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            HttpServletRequest http) {
        return adminManagementService.disable(adminId, user.accountId(), ClientInfo.from(http));
    }

    @PostMapping("/{adminId}/enable")
    @Operation(summary = "Switch a disabled admin back on",
            description = "404 for an id that is not a disabled admin. The admin signs in with their old password.")
    public AdminResponse enable(@PathVariable Long adminId,
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            HttpServletRequest http) {
        return adminManagementService.enable(adminId, user.accountId(), ClientInfo.from(http));
    }

    @PutMapping("/{adminId}")
    @Operation(summary = "Change an admin's username, name and email",
            description = "All four are required. 400 on the field username or email when another account has it; 404 for an id "
                    + "that is not an admin.")
    public AdminResponse update(@PathVariable Long adminId, @Valid @RequestBody AdminUpdateRequest request,
            HttpServletRequest http) {
        return adminManagementService.update(adminId, request, ClientInfo.from(http));
    }

    @PutMapping("/{adminId}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Set an admin's password", description = "404 for an id that is not an admin.")
    public void changePassword(@PathVariable Long adminId, @Valid @RequestBody AdminPasswordRequest request,
            HttpServletRequest http) {
        adminManagementService.changePassword(adminId, request, ClientInfo.from(http));
    }
}
