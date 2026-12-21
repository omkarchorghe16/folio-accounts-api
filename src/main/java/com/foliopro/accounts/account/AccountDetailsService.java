package com.foliopro.accounts.account;

import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.reference.CountryRepository;
import com.foliopro.accounts.reference.InvestmentIndustry;
import com.foliopro.accounts.reference.InvestmentIndustryRepository;
import com.foliopro.accounts.reference.Profession;
import com.foliopro.accounts.reference.ProfessionRepository;
import com.foliopro.accounts.reference.State;
import com.foliopro.accounts.reference.StateRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The rules for an account's details, the same at registration and when a person edits their profile: age, location,
 * profession, industries and retirement year. Every broken rule is reported together.
 */
@Component
public class AccountDetailsService {
    private static final int MINIMUM_AGE = 18;
    private static final int MAXIMUM_AGE = 120;
    private static final int MAXIMUM_YEARS_TO_RETIREMENT = 80;

    private final CountryRepository countryRepository;
    private final StateRepository stateRepository;
    private final ProfessionRepository professionRepository;
    private final InvestmentIndustryRepository industryRepository;
    private final Clock clock;

    public AccountDetailsService(CountryRepository countryRepository, StateRepository stateRepository,
            ProfessionRepository professionRepository, InvestmentIndustryRepository industryRepository, Clock clock) {
        this.countryRepository = countryRepository;
        this.stateRepository = stateRepository;
        this.professionRepository = professionRepository;
        this.industryRepository = industryRepository;
        this.clock = clock;
    }

    /** The values the checks looked up. */
    public record Checked(String stateCode, Profession profession, Set<InvestmentIndustry> industries) {
    }

    /**
     * @param extraProblems problems the caller found already, so all of them are reported together
     * @throws InvalidRegistrationException when any rule is broken
     */
    public Checked check(AccountDetails details, Map<String, String> extraProblems) {
        Map<String, String> problems = new LinkedHashMap<>(extraProblems);
        checkAge(details.dateOfBirth(), problems);
        checkRetirementYear(details.retirementTargetYear(), problems);
        String stateCode = checkLocation(details, problems);
        Profession profession = findProfession(details.professionId(), problems);
        Set<InvestmentIndustry> industries = findIndustries(details.industryIds(), problems);
        if (!problems.isEmpty()) {
            throw new InvalidRegistrationException(problems);
        }
        return new Checked(stateCode, profession, industries);
    }

    /** Copies checked details onto an account. Needs an open transaction: the investment focus is lazy. */
    public void apply(Account account, AccountDetails details, Checked checked) {
        account.setDateOfBirth(details.dateOfBirth());
        account.setCountryCode(details.countryCode());
        account.setStateCode(checked.stateCode());
        account.setCity(blankToNull(details.city()));
        account.setAddress(blankToNull(details.address()));
        account.setProfession(checked.profession());
        account.setAnnualIncome(details.annualIncome());
        account.setRiskTolerance(details.riskTolerance());
        account.setRiskCapacity(details.riskCapacity());
        account.setRetirementTargetAmount(details.retirementTargetAmount());
        account.setRetirementTargetYear(details.retirementTargetYear());
        account.setCurrentYearTarget(details.currentYearTarget());
        account.getInvestmentFocus().clear();
        account.getInvestmentFocus().addAll(checked.industries());
    }

    private void checkAge(LocalDate dateOfBirth, Map<String, String> problems) {
        if (dateOfBirth == null) {
            return;
        }
        int age = Period.between(dateOfBirth, LocalDate.now(clock)).getYears();
        if (age < MINIMUM_AGE) {
            problems.put("dateOfBirth", "You must be at least " + MINIMUM_AGE + " years old");
        } else if (age > MAXIMUM_AGE) {
            problems.put("dateOfBirth", "Enter a valid date of birth");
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
    private String checkLocation(AccountDetails details, Map<String, String> problems) {
        if (!countryRepository.existsById(details.countryCode())) {
            problems.put("countryCode", "Not a known country");
            return null;
        }
        boolean hasStates = stateRepository.existsForCountry(details.countryCode());
        String stateCode = blankToNull(details.stateCode());
        if (!hasStates) {
            if (stateCode != null) {
                problems.put("stateCode", "This country has no state list; leave it blank");
            }
            return null;
        }
        if (stateCode == null) {
            problems.put("stateCode", "State is required for this country");
        } else if (!stateRepository.existsById(new State.StateId(details.countryCode(), stateCode))) {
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
        Set<Long> wanted = industryIds == null ? Set.of() : new LinkedHashSet<>(industryIds);
        List<InvestmentIndustry> found = industryRepository.findAllById(wanted).stream()
                .filter(InvestmentIndustry::isActive)
                .toList();
        if (found.size() != wanted.size()) {
            problems.put("industryIds", "One of the industries is not known");
        }
        return new LinkedHashSet<>(found);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
