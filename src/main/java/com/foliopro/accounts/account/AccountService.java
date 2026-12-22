package com.foliopro.accounts.account;

import com.foliopro.accounts.common.security.LoginAttemptLimiter;
import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import com.foliopro.accounts.reference.Country;
import com.foliopro.accounts.reference.CountryRepository;
import com.foliopro.accounts.reference.InvestmentIndustry;
import com.foliopro.accounts.reference.Profession;
import com.foliopro.accounts.reference.State;
import com.foliopro.accounts.reference.StateRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.Comparator;
import java.util.List;

/** Reads accounts for their owner and for the admin. */
@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final CountryRepository countryRepository;
    private final StateRepository stateRepository;
    private final Clock clock;
    private final LoginAttemptLimiter limiter;

    public AccountService(AccountRepository accountRepository, CountryRepository countryRepository,
            StateRepository stateRepository, Clock clock, LoginAttemptLimiter limiter) {
        this.limiter = limiter;
        this.accountRepository = accountRepository;
        this.countryRepository = countryRepository;
        this.stateRepository = stateRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        return describeAccount(account);
    }

    @Transactional(readOnly = true)
    public AccountPageResponse listAccounts(int page, int size, String search) {
        PageRequest paging = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        String text = search == null ? "" : search.trim().toLowerCase(java.util.Locale.ROOT);
        Page<Account> found = text.isEmpty() ? accountRepository.findAll(paging)
                : accountRepository.search("%" + text + "%", paging);
        List<AccountSummaryResponse> accounts = found.getContent().stream()
                .map(account -> AccountSummaryResponse.from(account, UnlockKeys.anyLocked(limiter, account)))
                .toList();
        return new AccountPageResponse(accounts, page, size, found.getTotalElements());
    }

    /** Needs an open transaction: the profession and the investment focus are read lazily. */
    public AccountResponse describeAccount(Account account) {
        Country country = countryRepository.findById(account.getCountryCode()).orElseThrow();
        State state = account.getStateCode() == null ? null
                : stateRepository.findById(new State.StateId(account.getCountryCode(), account.getStateCode()))
                .orElse(null);
        Profession profession = account.getProfession();
        List<AccountResponse.FocusIndustry> focus = account.getInvestmentFocus().stream()
                .sorted(Comparator.comparing((InvestmentIndustry industry) -> industry.getSector().getName())
                        .thenComparing(InvestmentIndustry::getName))
                .map(industry -> new AccountResponse.FocusIndustry(industry.getId(), industry.getName(),
                        industry.getSector().getName()))
                .toList();
        return new AccountResponse(account.getId(), account.getFirstName(), account.getLastName(), account.getEmail(),
                account.getDateOfBirth(),
                account.getDateOfBirth() == null ? null : Period.between(account.getDateOfBirth(), LocalDate.now(clock)).getYears(),
                country.getCode(), country.getName(), country.getCurrencyCode(), account.getStateCode(),
                state == null ? null : state.getName(), account.getCity(), account.getAddress(),
                profession == null ? null : new AccountResponse.Named(profession.getId(), profession.getName()),
                account.getAnnualIncome(), account.getRiskTolerance(), account.getRiskCapacity(),
                account.getRetirementTargetAmount(), account.getRetirementTargetYear(),
                account.getCurrentYearTarget(), focus, account.getCreatedAt(), account.hasRecoveryCode(),
                account.isMustChangePassword());
    }
}
