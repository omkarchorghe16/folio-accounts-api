package com.foliopro.accounts.recovery;

import com.foliopro.accounts.session.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The steps that start from an emailed link, so they need no sign in: forgot password, reset password, confirm email. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Recovery", description = "Forgot password, reset password and confirming a new email address")
public class RecoveryController {

    private final PasswordRecoveryService passwordRecoveryService;
    private final EmailChangeService emailChangeService;

    public RecoveryController(PasswordRecoveryService passwordRecoveryService, EmailChangeService emailChangeService) {
        this.passwordRecoveryService = passwordRecoveryService;
        this.emailChangeService = emailChangeService;
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Email a link to reset the password",
            description = "Always 202, whether or not the address has an account, so the answer cannot be used to find "
                    + "out who has one. An active person's account gets an email with a link that works once for 60 "
                    + "minutes; the admin account and deleted accounts get nothing. 429 (with Retry-After) after too "
                    + "many requests for one address.")
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {
        passwordRecoveryService.requestReset(request.email(), ClientInfo.from(http));
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Choose a new password with the emailed link",
            description = "400 on the field token when the link is unknown, used or expired, and on newPassword when the "
                    + "password breaks a rule. Every sign-in of the account ends, and a sign-in lock is lifted.")
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request, HttpServletRequest http) {
        passwordRecoveryService.resetPassword(request.token(), request.newPassword(), ClientInfo.from(http));
    }

    @PostMapping("/confirm-email")
    @Operation(summary = "Confirm a new email address with the emailed link",
            description = "The link goes to the new address, so opening it proves the person owns it. 400 on the field "
                    + "token when the link is unknown, used or expired, or the address was taken meanwhile. Other "
                    + "sign-ins stay; the next sign in uses the new address.")
    public ConfirmEmailResponse confirmEmail(@Valid @RequestBody ConfirmEmailRequest request, HttpServletRequest http) {
        return new ConfirmEmailResponse(emailChangeService.confirm(request.token(), ClientInfo.from(http)));
    }
}
