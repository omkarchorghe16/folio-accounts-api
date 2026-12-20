package com.foliopro.accounts.auth;

import com.foliopro.accounts.common.security.AuthProperties;
import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.reference.InvestmentIndustryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Creates the admin account at start-up when no admin exists. The name and password come from app.auth.admin-username and
 * admin-password (admin / admin for now). The personal details are placeholders to be replaced later: the account is
 * only the place where the admin sign in is kept. An existing admin is never changed.
 */
@Component
public class AdminAccountSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminAccountSeeder.class);
    private static final String ADMIN_ROLE = "ADMIN";
    private static final String ADMIN_EMAIL = "admin@folio-pro.local";
    private static final LocalDate PLACEHOLDER_BIRTH_DATE = LocalDate.of(1990, 1, 1);
    private static final int MIDDLE_RISK = 50;

    private final AccountRepository accountRepository;
    private final InvestmentIndustryRepository industryRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties properties;
    private final Clock clock;

    public AdminAccountSeeder(AccountRepository accountRepository, InvestmentIndustryRepository industryRepository,
            PasswordEncoder passwordEncoder, AuthProperties properties, Clock clock) {
        this.accountRepository = accountRepository;
        this.industryRepository = industryRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        if (accountRepository.existsByRole(ADMIN_ROLE)) {
            return;
        }
        Account admin = new Account("Admin", "Account", ADMIN_EMAIL, passwordEncoder.encode(properties.adminPassword()),
                PLACEHOLDER_BIRTH_DATE, "US", clock.instant());
        admin.setUsername(properties.adminUsername());
        admin.setRole(ADMIN_ROLE);
        admin.setRiskTolerance(MIDDLE_RISK);
        admin.setRiskCapacity(MIDDLE_RISK);
        industryRepository.findAll().stream().findFirst().ifPresent(industry -> admin.getInvestmentFocus().add(industry));
        accountRepository.save(admin);
        log.info("Created the admin account: accountId={}", admin.getId());
    }
}
