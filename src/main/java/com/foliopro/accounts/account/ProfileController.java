package com.foliopro.accounts.account;

import com.foliopro.accounts.auth.AuthInterceptor;
import com.foliopro.accounts.common.security.AuthenticatedUser;
import com.foliopro.accounts.recovery.ConfirmEmailResponse;
import com.foliopro.accounts.recovery.EmailChangeRequest;
import com.foliopro.accounts.recovery.EmailChangeService;
import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.ActivityPageResponse;
import com.foliopro.accounts.session.ActivityRecorder;
import com.foliopro.accounts.session.ClientInfo;
import com.foliopro.accounts.session.SessionResponse;
import com.foliopro.accounts.session.SessionService;
import com.foliopro.accounts.session.UserSession;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The signed-in person's profile, password, sign-ins and activity. Every call needs an access token. */
@RestController
@RequestMapping("/api/v1/accounts/me")
@Validated
@Tag(name = "Profile", description = "The signed-in person's profile, password, sign-ins and activity")
public class ProfileController {
    private static final String REVOKED = "REVOKED";

    private final ProfileService profileService;
    private final SessionService sessionService;
    private final ActivityRecorder activityRecorder;
    private final EmailChangeService emailChangeService;

    public ProfileController(ProfileService profileService, SessionService sessionService,
            ActivityRecorder activityRecorder, EmailChangeService emailChangeService) {
        this.emailChangeService = emailChangeService;
        this.profileService = profileService;
        this.sessionService = sessionService;
        this.activityRecorder = activityRecorder;
    }

    @PutMapping
    @Operation(summary = "Change my profile",
            description = "Send the whole form: an optional value left out is cleared. 400 with a message per field "
                    + "when a rule is broken. The email is changed with POST /api/v1/accounts/me/email.")
    public AccountResponse updateMyProfile(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            @Valid @RequestBody ProfileUpdateRequest request, HttpServletRequest http) {
        return profileService.updateProfile(user.accountId(), user.sessionId(), request, ClientInfo.from(http));
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Change my password",
            description = "Needs the current password (400 on the field currentPassword when it is wrong; 429 after "
                    + "too many wrong ones). Every other sign-in of the account is ended.")
    public void changeMyPassword(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            @Valid @RequestBody PasswordChangeRequest request, HttpServletRequest http) {
        profileService.changePassword(user.accountId(), user.sessionId(), request, ClientInfo.from(http));
    }

    @PostMapping("/recovery-code")
    @Operation(summary = "Make a new recovery code",
            description = "Needs the password (400 on the field currentPassword when it is wrong; 429 after too many wrong "
                    + "ones; 403 for an admin account). The answer holds the new code, shown only now; the old code stops "
                    + "working. The code resets the password without email (POST /api/v1/auth/reset-with-code).")
    public RecoveryCodeResponse createMyRecoveryCode(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            @Valid @RequestBody RecoveryCodeRequest request, HttpServletRequest http) {
        return new RecoveryCodeResponse(
                profileService.createRecoveryCode(user.accountId(), user.sessionId(), request, ClientInfo.from(http)));
    }

    @PostMapping("/email")
    @Operation(summary = "Change my email address",
            description = "Needs the password (400 on the field password when it is wrong; 429 after too many wrong ones) "
                    + "and a new address that is not used (400 on the field newEmail). The address changes at once and no "
                    + "email is sent; other sign-ins stay, and the next sign in uses the new address. The answer holds it.")
    public ConfirmEmailResponse changeMyEmail(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            @Valid @RequestBody EmailChangeRequest request, HttpServletRequest http) {
        return new ConfirmEmailResponse(
                emailChangeService.changeEmail(user.accountId(), user.sessionId(), request, ClientInfo.from(http)));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete my account",
            description = "Needs the password (400 on the field password when it is wrong; 429 after too many wrong ones; "
                    + "403 for an admin account). The account is marked DELETED and every sign in ends; no data is erased, "
                    + "the email becomes free for a new account, and the person can no longer sign in.")
    public void deleteMyAccount(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            @Valid @RequestBody AccountDeleteRequest request, HttpServletRequest http) {
        profileService.deleteAccount(user.accountId(), user.sessionId(), request, ClientInfo.from(http));
    }

    @GetMapping("/sessions")
    @Operation(summary = "List my active sign-ins", description = "The one that asked has current = true.")
    public List<SessionResponse> listMySessions(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user) {
        return sessionService.listSessions(user.accountId(), user.sessionId());
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "End one of my sign-ins",
            description = "404 for an id that is not one of my active sign-ins. Ending the current one signs me out.")
    public void endMySession(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            @PathVariable String sessionId, HttpServletRequest http) {
        UserSession ended = sessionService.endSessionById(sessionId, user.accountId(), REVOKED);
        activityRecorder.record(user.accountId(), ended.getId(), ActivityEvent.SESSION_ENDED,
                ended.getId().equals(user.sessionId()) ? "Ended this sign-in" : "Ended from another sign-in",
                ClientInfo.from(http));
    }

    @GetMapping("/activity")
    @Operation(summary = "List my sign-in activity", description = "Newest first.")
    public ActivityPageResponse listMyActivity(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return activityRecorder.listActivity(user.accountId(), page, size);
    }
}
