package com.foliopro.accounts.admin;

import com.foliopro.accounts.account.AccountDeletionService;
import com.foliopro.accounts.account.AccountPageResponse;
import com.foliopro.accounts.account.AccountService;
import com.foliopro.accounts.account.AccountUnlockService;
import com.foliopro.accounts.account.UnlockResponse;
import com.foliopro.accounts.account.TemporaryPasswordResponse;
import com.foliopro.accounts.account.TemporaryPasswordService;
import com.foliopro.accounts.session.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/accounts")
@Validated
@Tag(name = "Admin accounts", description = "Who has registered. Needs an admin token.")
public class AdminAccountController {

    private final AccountService accountService;
    private final TemporaryPasswordService temporaryPasswordService;
    private final AccountUnlockService unlockService;
    private final AccountDeletionService deletionService;

    public AdminAccountController(AccountService accountService, TemporaryPasswordService temporaryPasswordService,
            AccountUnlockService unlockService, AccountDeletionService deletionService) {
        this.deletionService = deletionService;
        this.unlockService = unlockService;
        this.accountService = accountService;
        this.temporaryPasswordService = temporaryPasswordService;
    }

    @PostMapping("/{accountId}/temporary-password")
    @Operation(summary = "Give a person a temporary password",
            description = "For someone who lost both the password and the recovery code. The answer holds the password, shown "
                    + "only now: hand it over. Every sign-in of the account ends, and the person must choose their own password "
                    + "at the next sign in (the token answer says mustChangePassword). 404 for an id that is not an active "
                    + "person's account.")
    public TemporaryPasswordResponse issueTemporaryPassword(@PathVariable Long accountId, HttpServletRequest http) {
        return new TemporaryPasswordResponse(temporaryPasswordService.issueTemporaryPassword(accountId, ClientInfo.from(http)));
    }

    @PostMapping("/{accountId}/unlock")
    @Operation(summary = "Open a locked sign in",
            description = "Clears the count of wrong passwords and recovery codes of the account, so the person can try again "
                    + "at once instead of waiting out the lock. Changes no password and ends no sign-in. 404 for an id that "
                    + "is not an active person's account.")
    public UnlockResponse unlock(@PathVariable Long accountId, HttpServletRequest http) {
        return new UnlockResponse(unlockService.unlock(accountId, ClientInfo.from(http)));
    }

    @DeleteMapping("/{accountId}")
    @Operation(summary = "Delete a person's account (soft)",
            description = "The status becomes DELETED and every sign-in of the account ends, but no data is erased. The email "
                    + "becomes free, so the same address can register again. 404 for an id that is not an active person's "
                    + "account (the admin cannot be deleted).")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@PathVariable Long accountId, HttpServletRequest http) {
        deletionService.deleteByAdmin(accountId, ClientInfo.from(http));
    }

    @GetMapping
    @Operation(summary = "List accounts, newest first",
            description = "With q, only accounts whose email or name contains the text. Names, email, country, status and the recovery state (locked, hasRecoveryCode, "
                    + "mustChangePassword) only: no income, address or targets.")
    public AccountPageResponse listAccounts(@RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) @Size(max = 100) String q) {
        return accountService.listAccounts(page, size, q);
    }
}
