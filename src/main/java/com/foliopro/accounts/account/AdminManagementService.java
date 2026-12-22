package com.foliopro.accounts.account;

import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.common.exception.DuplicateEmailException;
import com.foliopro.accounts.common.exception.DuplicateUsernameException;
import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import com.foliopro.accounts.recovery.PasswordRecoveryService;
import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.ActivityRecorder;
import com.foliopro.accounts.session.ClientInfo;
import com.foliopro.accounts.session.SessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lists admins, adds an admin, and sets an admin's password. Only an admin token reaches these calls. */
@Service
public class AdminManagementService {
    private static final Logger log = LoggerFactory.getLogger(AdminManagementService.class);
    public static final String ADMIN_ROLE = "ADMIN";
    private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();
    private static final int MAXIMUM_PASSWORD_BYTES = 72;
    private static final LocalDate PLACEHOLDER_BIRTH_DATE = LocalDate.of(1990, 1, 1);
    private static final String PLACEHOLDER_COUNTRY = "US";

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;
    private final ActivityRecorder activityRecorder;
    private final Clock clock;
    private final PasswordRecoveryService passwordRecoveryService;

    public AdminManagementService(AccountRepository accountRepository, PasswordEncoder passwordEncoder,
            SessionService sessionService, ActivityRecorder activityRecorder, Clock clock,
            PasswordRecoveryService passwordRecoveryService) {
        this.passwordRecoveryService = passwordRecoveryService;
        this.accountRepository = accountRepository;
        this.sessionService = sessionService;
        this.activityRecorder = activityRecorder;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AdminResponse> listAdmins() {
        return accountRepository.findByRoleOrderByIdAsc(ADMIN_ROLE).stream().map(AdminResponse::from).toList();
    }

    @Transactional
    public AdminResponse createAdmin(AdminCreateRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        boolean invite = request.password() == null || request.password().isBlank();
        if (!invite) {
            checkPasswordBytes(request.password());
        }
        if (accountRepository.findByUsernameIgnoreCase(username).isPresent()) {
            throw new DuplicateUsernameException();
        }
        if (accountRepository.existsByEmail(email)) {
            throw new DuplicateEmailException();
        }
        Account admin = new Account(request.firstName().trim(), request.lastName().trim(), email,
                passwordEncoder.encode(invite ? unusablePassword() : request.password()), PLACEHOLDER_BIRTH_DATE, PLACEHOLDER_COUNTRY,
                clock.instant());
        admin.setUsername(username);
        admin.setRole(ADMIN_ROLE);
        Account saved = accountRepository.save(admin);
        log.info("Created an admin account: accountId={} invited={}", saved.getId(), invite);
        if (invite) {
            passwordRecoveryService.inviteAdmin(saved);
        }
        return AdminResponse.from(saved);
    }

    /**
     * Changes the username, name and email of an admin. A username or email another account has is refused (400 on that
     * field). An admin who signs in with the old username keeps their sessions; the new username works at the next sign in.
     */
    @Transactional
    public AdminResponse update(Long adminId, AdminUpdateRequest request, ClientInfo client) {
        Account admin = accountRepository.findById(adminId)
                .filter(account -> ADMIN_ROLE.equals(account.getRole()) && !"DELETED".equals(account.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("No admin with this id"));
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (accountRepository.findByUsernameIgnoreCase(username).filter(other -> !other.getId().equals(adminId)).isPresent()) {
            throw new DuplicateUsernameException();
        }
        if (accountRepository.findByEmail(email).filter(other -> !other.getId().equals(adminId)).isPresent()) {
            throw new DuplicateEmailException();
        }
        admin.setUsername(username);
        admin.setFirstName(request.firstName().trim());
        admin.setLastName(request.lastName().trim());
        admin.setEmail(email, clock.instant());
        activityRecorder.record(adminId, null, ActivityEvent.PROFILE_UPDATED, "Details changed by an admin", client);
        log.info("Changed the details of an admin account: accountId={}", admin.getId());
        return AdminResponse.from(admin);
    }

    /** Sends the invitation again (the earlier link stops working). */
    @Transactional
    public void resendInvite(Long adminId) {
        Account admin = accountRepository.findById(adminId)
                .filter(account -> ADMIN_ROLE.equals(account.getRole()) && "ACTIVE".equals(account.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("No admin with this id"));
        passwordRecoveryService.inviteAdmin(admin);
    }

    /** A password nobody knows, so that the account cannot be signed in to before the admin chooses their own. */
    private static String unusablePassword() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @Transactional
    public void changePassword(Long adminId, AdminPasswordRequest request, ClientInfo client) {
        checkPasswordBytes(request.newPassword());
        Account admin = accountRepository.findById(adminId)
                .filter(account -> ADMIN_ROLE.equals(account.getRole()))
                .orElseThrow(() -> new ResourceNotFoundException("No admin with this id"));
        admin.setPasswordHash(passwordEncoder.encode(request.newPassword()), clock.instant());
        int ended = sessionService.endOtherSessions(adminId, null, "PASSWORD_RESET");
        activityRecorder.record(adminId, null, ActivityEvent.PASSWORD_CHANGED, "Reset by an admin; " + ended
                + " sign-in(s) ended", client);
        log.info("Changed an admin password: accountId={} sessionsEnded={}", admin.getId(), ended);
    }

    /**
     * Switches an admin off without deleting the account: every sign-in of it ends and it cannot sign in again until it is
     * switched on. Refused for the admin who asks (they would lock themselves out) and for the last active admin.
     */
    @Transactional
    public AdminResponse disable(Long adminId, Long actingAdminId, ClientInfo client) {
        Account admin = findAdmin(adminId, "ACTIVE");
        if (adminId.equals(actingAdminId)) {
            throw new InvalidRegistrationException(Map.of("admin", "You cannot switch off your own account"));
        }
        long active = accountRepository.findByRoleOrderByIdAsc(ADMIN_ROLE).stream()
                .filter(account -> "ACTIVE".equals(account.getStatus())).count();
        if (active <= 1) {
            throw new InvalidRegistrationException(Map.of("admin", "The last active admin cannot be switched off"));
        }
        admin.disable(clock.instant());
        int ended = sessionService.endOtherSessions(adminId, null, "ADMIN_DISABLED");
        activityRecorder.record(adminId, null, ActivityEvent.ADMIN_DISABLED, "Switched off by admin " + actingAdminId + "; "
                + ended + " sign-in(s) ended", client);
        log.info("Disabled an admin account: accountId={} by={} sessionsEnded={}", admin.getId(), actingAdminId, ended);
        return AdminResponse.from(admin);
    }

    /** Switches a disabled admin back on. */
    @Transactional
    public AdminResponse enable(Long adminId, Long actingAdminId, ClientInfo client) {
        Account admin = findAdmin(adminId, "DISABLED");
        admin.enable(clock.instant());
        activityRecorder.record(adminId, null, ActivityEvent.ADMIN_ENABLED, "Switched on by admin " + actingAdminId, client);
        log.info("Enabled an admin account: accountId={} by={}", admin.getId(), actingAdminId);
        return AdminResponse.from(admin);
    }

    private Account findAdmin(Long adminId, String status) {
        return accountRepository.findById(adminId)
                .filter(account -> ADMIN_ROLE.equals(account.getRole()) && status.equals(account.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("No " + status.toLowerCase(Locale.ROOT) + " admin with this id"));
    }

    private void checkPasswordBytes(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAXIMUM_PASSWORD_BYTES) {
            throw new InvalidRegistrationException(Map.of("password", "Use at most " + MAXIMUM_PASSWORD_BYTES + " bytes"));
        }
    }
}
