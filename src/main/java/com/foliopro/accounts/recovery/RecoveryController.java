package com.foliopro.accounts.recovery;

import com.foliopro.accounts.session.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The steps that need no sign in: reset the password with the recovery code (the way the app uses), and the three that start
 * from an emailed link (forgot password, reset password, confirm email), which stay for mail that was already sent and for
 * the admin invitation, but are not offered while no email is sent.
 */
@RestController
@RequestMapping("/api/v1/auth")
@SecurityRequirements
@Tag(name = "Recovery", description = "Forgot password, reset password and confirming a new email address")
public class RecoveryController {

    private final PasswordRecoveryService passwordRecoveryService;
    private final EmailChangeService emailChangeService;
    private final RecoveryCodeResetService recoveryCodeResetService;

    public RecoveryController(PasswordRecoveryService passwordRecoveryService, EmailChangeService emailChangeService,
            RecoveryCodeResetService recoveryCodeResetService) {
        this.passwordRecoveryService = passwordRecoveryService;
        this.emailChangeService = emailChangeService;
        this.recoveryCodeResetService = recoveryCodeResetService;
    }

    @PostMapping("/reset-with-code")
    @Operation(summary = "Choose a new password with the recovery code",
            description = "No email is sent: the person gives the email of the account and the recovery code kept since "
                    + "registration. 400 on the field recoveryCode when the email or the code is not right (the answer never "
                    + "says which), and on newPassword when the password breaks a rule (the code is kept then). 429 (with "
                    + "Retry-After) after too many wrong codes for one address. On success every sign-in of the account ends, "
                    + "a sign-in lock is lifted, and the answer holds a NEW recovery code, shown only now.")
    public ResetWithCodeResponse resetWithCode(@Valid @RequestBody ResetWithCodeRequest request, HttpServletRequest http) {
        return new ResetWithCodeResponse(recoveryCodeResetService.resetPassword(request, ClientInfo.from(http)));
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
