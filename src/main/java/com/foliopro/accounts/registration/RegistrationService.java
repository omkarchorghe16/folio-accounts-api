package com.foliopro.accounts.registration;

import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.account.AccountDetailsService;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.account.AccountService;
import com.foliopro.accounts.common.exception.DuplicateEmailException;
import com.foliopro.accounts.common.exception.ForbiddenException;
import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.common.security.PasswordPolicy;
import com.foliopro.accounts.identity.RecoveryCodes;
import com.foliopro.accounts.site.SiteService;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Creates accounts. The field checks (lengths, formats) are on {@link RegistrationRequest}; the rules that need the
 * database or the date are here, and all broken rules are reported together so the form can mark every field at once.
 */
@Service
public class RegistrationService {
    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);
    static final String REGISTRATION_CLOSED = "Registration is closed right now. Ask the administrator.";
    private static final String REGISTRATIONS_METRIC = "accounts.registrations";

    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final AccountDetailsService accountDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final MeterRegistry meterRegistry;
    private final SiteService siteService;
    private final Clock clock;

    public RegistrationService(AccountRepository accountRepository, AccountService accountService,
            AccountDetailsService accountDetailsService, PasswordEncoder passwordEncoder,
            MeterRegistry meterRegistry, SiteService siteService, Clock clock) {
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.accountDetailsService = accountDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.meterRegistry = meterRegistry;
        this.siteService = siteService;
        this.clock = clock;
    }

    /**
     * @throws InvalidRegistrationException when a rule is broken; the details name every field
     * @throws DuplicateEmailException      when the email already has an account
     */
    @Transactional
    public RegistrationResponse registerAccount(RegistrationRequest request) {
        if (!siteService.isRegistrationOpen()) {
            countRegistration("closed");
            throw new ForbiddenException(REGISTRATION_CLOSED);
        }
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Map<String, String> problems = new LinkedHashMap<>();
        PasswordPolicy.problemWith(request.password(), email, request.firstName(), request.lastName())
                .ifPresent(problem -> problems.put("password", problem));
        AccountDetailsService.Checked checked;
        try {
            checked = accountDetailsService.check(request, problems);
        } catch (InvalidRegistrationException exception) {
            countRegistration("invalid");
            throw exception;
        }
        if (accountRepository.existsByEmail(email)) {
            countRegistration("duplicate");
            throw new DuplicateEmailException();
        }
        Account account = new Account(request.firstName().trim(), request.lastName().trim(), email,
                passwordEncoder.encode(request.password()), request.dateOfBirth(), request.countryCode(),
                clock.instant());
        accountDetailsService.apply(account, request, checked);
        String recoveryCode = RecoveryCodes.newCode();
        account.setRecoveryCodeHash(RecoveryCodes.hash(recoveryCode), clock.instant());
        Account saved = saveAccount(account);
        countRegistration("created");
        log.info("Account registered: accountId={} country={} industries={}", saved.getId(), saved.getCountryCode(),
                checked.industries().size());
        return new RegistrationResponse(accountService.describeAccount(saved), recoveryCode);
    }

    // ---- Saving ----

    private Account saveAccount(Account account) {
        try {
            return accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            // Two registrations with the same email at the same moment: the database's unique key decides.
            countRegistration("duplicate");
            throw new DuplicateEmailException();
        }
    }

    private void countRegistration(String outcome) {
        meterRegistry.counter(REGISTRATIONS_METRIC, "outcome", outcome).increment();
    }
}
