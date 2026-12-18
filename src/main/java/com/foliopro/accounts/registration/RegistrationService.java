package com.foliopro.accounts.registration;

import com.foliopro.accounts.account.Account;
import com.foliopro.accounts.account.AccountRepository;
import com.foliopro.accounts.account.AccountResponse;
import com.foliopro.accounts.account.AccountService;
import com.foliopro.accounts.common.exception.DuplicateEmailException;
import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.reference.CountryRepository;
import com.foliopro.accounts.reference.InvestmentIndustry;
import com.foliopro.accounts.reference.InvestmentIndustryRepository;
import com.foliopro.accounts.reference.Profession;
import com.foliopro.accounts.reference.ProfessionRepository;
import com.foliopro.accounts.reference.State;
import com.foliopro.accounts.reference.StateRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Creates accounts. The field checks (lengths, formats) are on {@link RegistrationRequest}; the rules that need the
 * database or the date are here, and all broken rules are reported together so the form can mark every field at once.
 */
@Service
public class RegistrationService {
    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);
    private static final int MINIMUM_AGE = 18;
    private static final int MAXIMUM_AGE = 120;
    private static final int MAXIMUM_PASSWORD_BYTES = 72;
    private static final int MAXIMUM_YEARS_TO_RETIREMENT = 80;
    private static final String REGISTRATIONS_METRIC = "accounts.registrations";

    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final CountryRepository countryRepository;
    private final StateRepository stateRepository;
    private final ProfessionRepository professionRepository;
    private final InvestmentIndustryRepository industryRepository;
    private final PasswordEncoder passwordEncoder;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public RegistrationService(AccountRepository accountRepository, AccountService accountService,
            CountryRepository countryRepository, StateRepository stateRepository,
            ProfessionRepository professionRepository, InvestmentIndustryRepository industryRepository,
            PasswordEncoder passwordEncoder, MeterRegistry meterRegistry, Clock clock) {
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.countryRepository = countryRepository;
        this.stateRepository = stateRepository;
        this.professionRepository = professionRepository;
        this.industryRepository = industryRepository;
        this.passwordEncoder = passwordEncoder;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    /**
     * @throws InvalidRegistrationException when a rule is broken; the details name every field
     * @throws DuplicateEmailException      when the email already has an account
     */
    @Transactional
    public AccountResponse registerAccount(RegistrationRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Map<String, String> problems = new LinkedHashMap<>();
        checkAge(request.dateOfBirth(), problems);
        checkPassword(request.password(), problems);
        checkRetirementYear(request.retirementTargetYear(), problems);
        String stateCode = checkLocation(request, problems);
        Profession profession = findProfession(request.professionId(), problems);
        Set<InvestmentIndustry> industries = findIndustries(request.industryIds(), problems);
        if (!problems.isEmpty()) {
            countRegistration("invalid");
            throw new InvalidRegistrationException(problems);
        }
        if (accountRepository.existsByEmail(email)) {
            countRegistration("duplicate");
            throw new DuplicateEmailException();
        }
        Account account = new Account(request.firstName().trim(), request.lastName().trim(), email,
                passwordEncoder.encode(request.password()), request.dateOfBirth(), request.countryCode(),
                clock.instant());
        account.setStateCode(stateCode);
        account.setCity(blankToNull(request.city()));
        account.setAddress(blankToNull(request.address()));
        account.setProfession(profession);
        account.setAnnualIncome(request.annualIncome());
        account.setRiskTolerance(request.riskTolerance());
        account.setRiskCapacity(request.riskCapacity());
        account.setRetirementTargetAmount(request.retirementTargetAmount());
        account.setRetirementTargetYear(request.retirementTargetYear());
        account.setCurrentYearTarget(request.currentYearTarget());
        account.getInvestmentFocus().addAll(industries);
        Account saved = saveAccount(account);
        countRegistration("created");
        log.info("Account registered: accountId={} country={} industries={}", saved.getId(), saved.getCountryCode(),
                industries.size());
        return accountService.describeAccount(saved);
    }

    // ---- Rules ----

    private void checkAge(LocalDate dateOfBirth, Map<String, String> problems) {
        int age = Period.between(dateOfBirth, LocalDate.now(clock)).getYears();
        if (age < MINIMUM_AGE) {
            problems.put("dateOfBirth", "You must be at least " + MINIMUM_AGE + " years old");
        } else if (age > MAXIMUM_AGE) {
            problems.put("dateOfBirth", "Enter a valid date of birth");
        }
    }

    private void checkPassword(String password, Map<String, String> problems) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAXIMUM_PASSWORD_BYTES) {
            problems.put("password", "Use at most " + MAXIMUM_PASSWORD_BYTES + " bytes");
        }
    }

    private void checkRetirementYear(Integer year, Map<String, String> problems) {
        int thisYear = LocalDate.now(clock).getYear();
        if (year != null && (year < thisYear || year > thisYear + MAXIMUM_YEARS_TO_RETIREMENT)) {
            problems.put("retirementTargetYear", "Use a year from " + thisYear + " to "
                    + (thisYear + MAXIMUM_YEARS_TO_RETIREMENT));
        }
    }

    /** @return the state code to save: null for a country without states */
    private String checkLocation(RegistrationRequest request, Map<String, String> problems) {
        if (!countryRepository.existsById(request.countryCode())) {
            problems.put("countryCode", "Not a known country");
            return null;
        }
        boolean hasStates = stateRepository.existsForCountry(request.countryCode());
        String stateCode = blankToNull(request.stateCode());
        if (!hasStates) {
            if (stateCode != null) {
                problems.put("stateCode", "This country has no state list; leave it blank");
            }
            return null;
        }
        if (stateCode == null) {
            problems.put("stateCode", "State is required for this country");
        } else if (!stateRepository.existsById(new State.StateId(request.countryCode(), stateCode))) {
            problems.put("stateCode", "Not a known state of this country");
        }
        return stateCode;
    }

    private Profession findProfession(Long professionId, Map<String, String> problems) {
        if (professionId == null) {
            return null;
        }
        return professionRepository.findById(professionId)
                .filter(Profession::isActive)
                .orElseGet(() -> {
                    problems.put("professionId", "Not a known profession");
                    return null;
                });
    }

    private Set<InvestmentIndustry> findIndustries(List<Long> industryIds, Map<String, String> problems) {
        Set<Long> wanted = new LinkedHashSet<>(industryIds);
        List<InvestmentIndustry> found = industryRepository.findAllById(wanted).stream()
                .filter(InvestmentIndustry::isActive)
                .toList();
        if (found.size() != wanted.size()) {
            problems.put("industryIds", "One of the industries is not known");
        }
        return new LinkedHashSet<>(found);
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

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
