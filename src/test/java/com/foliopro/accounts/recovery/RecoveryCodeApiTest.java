package com.foliopro.accounts.recovery;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.foliopro.accounts.TestAccounts;
import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Getting back in without email: the recovery code, a new code from the profile, and an admin's temporary password. */
@SpringBootTest
@AutoConfigureMockMvc
class RecoveryCodeApiTest {
    private static final String NEW_PASSWORD = "Moonrise2027";
    private static final String CODE_PATTERN = "[A-Z2-9]{4}(-[A-Z2-9]{4}){3}";

    private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AccountRepository accounts;
    @Autowired
    private TransactionTemplate transaction;

    /** A new account; its recovery code is the second entry. */
    private record Registered(String email, String code, long id) {
    }

    private Registered signUp() throws Exception {
        String email = TestAccounts.newEmail();
        JsonNode account = TestAccounts.register(mvc, email);
        return new Registered(email, account.get("recoveryCode").asString(""), account.get("id").asLong(0));
    }

    private ResultActions resetWithCode(String email, String code, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/reset-with-code").contentType("application/json")
                .content("{\"email\":\"%s\",\"recoveryCode\":\"%s\",\"newPassword\":\"%s\"}".formatted(email, code, password)));
    }

    private int loginStatus(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andReturn().getResponse().getStatus();
    }

    private String bearerOf(String email) throws Exception {
        return "Bearer " + TestAccounts.login(mvc, email).get("accessToken").asString("");
    }

    private String newCodeOf(ResultActions result) throws Exception {
        MvcResult done = result.andExpect(status().isOk()).andExpect(jsonPath("$.recoveryCode").isString()).andReturn();
        return mapper.readTree(done.getResponse().getContentAsString()).get("recoveryCode").asString("");
    }

    @Test
    void theCodeResetsThePasswordEndsEverySignInAndGivesANewCode() throws Exception {
        Registered person = signUp();
        String oldBearer = bearerOf(person.email());
        assertThat(person.code()).matches(CODE_PATTERN);

        String next = newCodeOf(resetWithCode(person.email().toUpperCase(), person.code().toLowerCase().replace("-", " "),
                NEW_PASSWORD));

        assertThat(next).matches(CODE_PATTERN).isNotEqualTo(person.code());
        assertThat(loginStatus(person.email(), TestAccounts.PASSWORD)).isEqualTo(401);
        assertThat(loginStatus(person.email(), NEW_PASSWORD)).isEqualTo(200);
        mvc.perform(get("/api/v1/accounts/me").header("Authorization", oldBearer)).andExpect(status().isUnauthorized());
        resetWithCode(person.email(), person.code(), "Another2028").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.recoveryCode").exists());
        resetWithCode(person.email(), next, "Another2028").andExpect(status().isOk());
    }

    @Test
    void aWrongCodeAndAnUnknownEmailGetTheSameAnswer() throws Exception {
        Registered person = signUp();
        String wrong = resetWithCode(person.email(), "AAAA-BBBB-CCCC-DDDD", NEW_PASSWORD)
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        String unknown = resetWithCode(TestAccounts.newEmail(), person.code(), NEW_PASSWORD)
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();

        assertThat(mapper.readTree(wrong).get("details")).isEqualTo(mapper.readTree(unknown).get("details"));
        assertThat(mapper.readTree(wrong).get("details").get("recoveryCode").asString("")).contains("not correct");
        assertThat(loginStatus(person.email(), TestAccounts.PASSWORD)).isEqualTo(200);
    }

    @Test
    void tooManyWrongCodesLockThatAddressEvenForTheRightCode() throws Exception {
        Registered person = signUp();
        for (int attempt = 0; attempt < 5; attempt++) {
            resetWithCode(person.email(), "AAAA-BBBB-CCCC-DDDD", NEW_PASSWORD).andExpect(status().isBadRequest());
        }

        resetWithCode(person.email(), person.code(), NEW_PASSWORD).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void aWeakNewPasswordIsRefusedAndTheCodeIsKept() throws Exception {
        Registered person = signUp();

        resetWithCode(person.email(), person.code(), "Password123").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.newPassword").value(org.hamcrest.Matchers.containsString("too common")));
        resetWithCode(person.email(), person.code(), "short1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.newPassword").exists());

        resetWithCode(person.email(), person.code(), NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void anAccountWithoutACodeCannotUseThisWayAndTheAdminAccountNeverCan() throws Exception {
        Registered person = signUp();
        transaction.executeWithoutResult(status -> {
            Account account = accounts.findByEmail(person.email()).orElseThrow();
            account.setRecoveryCodeHash(null, java.time.Instant.now());
            accounts.save(account);
        });
        resetWithCode(person.email(), person.code(), NEW_PASSWORD).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/accounts/me").header("Authorization", bearerOf(person.email())))
                .andExpect(jsonPath("$.hasRecoveryCode").value(false));

        resetWithCode("admin@folio-pro.local", "AAAA-BBBB-CCCC-DDDD", NEW_PASSWORD).andExpect(status().isBadRequest());
    }

    @Test
    void aSignedInPersonMakesANewCodeWithThePasswordAndTheOldOneStopsWorking() throws Exception {
        Registered person = signUp();
        String bearer = bearerOf(person.email());

        mvc.perform(post("/api/v1/accounts/me/recovery-code").header("Authorization", bearer)
                        .contentType("application/json").content("{\"currentPassword\":\"WrongPass1\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.currentPassword").exists());
        String next = newCodeOf(mvc.perform(post("/api/v1/accounts/me/recovery-code").header("Authorization", bearer)
                .contentType("application/json").content("{\"currentPassword\":\"" + TestAccounts.PASSWORD + "\"}")));

        assertThat(next).matches(CODE_PATTERN).isNotEqualTo(person.code());
        resetWithCode(person.email(), person.code(), NEW_PASSWORD).andExpect(status().isBadRequest());
        resetWithCode(person.email(), next, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void makingACodeNeedsASignInAndIsNotForTheAdmin() throws Exception {
        mvc.perform(post("/api/v1/accounts/me/recovery-code").contentType("application/json")
                .content("{\"currentPassword\":\"x\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/accounts/me/recovery-code").header("Authorization", "Bearer " + TestAccounts.adminToken(mvc))
                .contentType("application/json").content("{\"currentPassword\":\"admin\"}")).andExpect(status().isForbidden());
    }

    // ---- an admin's temporary password ----

    private ResultActions temporaryPassword(String bearer, long accountId) throws Exception {
        return mvc.perform(post("/api/v1/admin/accounts/" + accountId + "/temporary-password").header("Authorization", bearer));
    }

    @Test
    void anAdminGivesATemporaryPasswordThatMustBeReplacedAtTheNextSignIn() throws Exception {
        Registered person = signUp();
        String oldBearer = bearerOf(person.email());
        String admin = "Bearer " + TestAccounts.adminToken(mvc);

        MvcResult issued = temporaryPassword(admin, person.id()).andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword").value(org.hamcrest.Matchers.matchesPattern("[A-Za-z2-9]{12}")))
                .andReturn();
        String temporary = mapper.readTree(issued.getResponse().getContentAsString()).get("temporaryPassword").asString("");

        assertThat(loginStatus(person.email(), TestAccounts.PASSWORD)).isEqualTo(401);
        mvc.perform(get("/api/v1/accounts/me").header("Authorization", oldBearer)).andExpect(status().isUnauthorized());
        MvcResult signIn = mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(person.email(), temporary)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mustChangePassword").value(true)).andReturn();
        String bearer = "Bearer " + mapper.readTree(signIn.getResponse().getContentAsString()).get("accessToken").asString("");
        mvc.perform(get("/api/v1/accounts/me").header("Authorization", bearer))
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        mvc.perform(post("/api/v1/accounts/me/password").header("Authorization", bearer).contentType("application/json")
                .content("{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(temporary, NEW_PASSWORD)))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(person.email(), NEW_PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    @Test
    void onlyAnAdminCanAndOnlyForAnActivePersonsAccount() throws Exception {
        Registered person = signUp();

        temporaryPassword(bearerOf(person.email()), person.id()).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/accounts/" + person.id() + "/temporary-password")).andExpect(status().isUnauthorized());
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        temporaryPassword(admin, 999_999L).andExpect(status().isNotFound());
        long adminId = accounts.findByUsernameIgnoreCase("admin").orElseThrow().getId();
        temporaryPassword(admin, adminId).andExpect(status().isNotFound());
    }

    // ---- an admin opens a locked sign in ----

    private ResultActions unlock(String bearer, long accountId) throws Exception {
        return mvc.perform(post("/api/v1/admin/accounts/" + accountId + "/unlock").header("Authorization", bearer));
    }

    private JsonNode listedAccount(String adminBearer, long accountId) throws Exception {
        String body = mvc.perform(get("/api/v1/admin/accounts?size=100").header("Authorization", adminBearer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        for (JsonNode account : mapper.readTree(body).get("accounts")) {
            if (account.get("id").asLong(0) == accountId) {
                return account;
            }
        }
        throw new AssertionError("account " + accountId + " is not in the first 100");
    }

    @Test
    void theListShowsWhoIsLockedAndWhoHasACode() throws Exception {
        Registered person = signUp();
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        JsonNode before = listedAccount(admin, person.id());
        assertThat(before.get("locked").asBoolean(false)).isFalse();
        assertThat(before.get("hasRecoveryCode").asBoolean(false)).isTrue();
        assertThat(before.get("mustChangePassword").asBoolean(false)).isFalse();
        assertThat(before.get("role").asString("")).isEqualTo("USER");

        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(loginStatus(person.email(), "WrongPass" + attempt)).isEqualTo(401);
        }
        assertThat(listedAccount(admin, person.id()).get("locked").asBoolean(false)).isTrue();
        temporaryPassword(admin, person.id()).andExpect(status().isOk());
        assertThat(listedAccount(admin, person.id()).get("mustChangePassword").asBoolean(false)).isTrue();
    }

    @Test
    void anAdminOpensALockedSignInAtOnce() throws Exception {
        Registered person = signUp();
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        for (int attempt = 0; attempt < 5; attempt++) {
            loginStatus(person.email(), "WrongPass" + attempt);
        }
        assertThat(loginStatus(person.email(), TestAccounts.PASSWORD)).isEqualTo(429);

        unlock(admin, person.id()).andExpect(status().isOk()).andExpect(jsonPath("$.wasLocked").value(true));

        assertThat(loginStatus(person.email(), TestAccounts.PASSWORD)).isEqualTo(200);
        assertThat(listedAccount(admin, person.id()).get("locked").asBoolean(false)).isFalse();
        unlock(admin, person.id()).andExpect(status().isOk()).andExpect(jsonPath("$.wasLocked").value(false));
    }

    @Test
    void unlockAlsoOpensTheRecoveryCodeLockAndIsForAdminsOnlyAndForActivePeople() throws Exception {
        Registered person = signUp();
        unlock(bearerOf(person.email()), person.id()).andExpect(status().isForbidden());
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        for (int attempt = 0; attempt < 5; attempt++) {
            resetWithCode(person.email(), "AAAA-BBBB-CCCC-DDDD", NEW_PASSWORD).andExpect(status().isBadRequest());
        }
        resetWithCode(person.email(), person.code(), NEW_PASSWORD).andExpect(status().isTooManyRequests());

        unlock(admin, person.id()).andExpect(jsonPath("$.wasLocked").value(true));
        resetWithCode(person.email(), person.code(), NEW_PASSWORD).andExpect(status().isOk());

        mvc.perform(post("/api/v1/admin/accounts/" + person.id() + "/unlock")).andExpect(status().isUnauthorized());
        unlock(admin, 999_999L).andExpect(status().isNotFound());
    }

    // ---- an admin deletes an account (soft) ----

    @Test
    void anAdminDeletesAnAccountSoftlyAndItsEmailCanRegisterAgain() throws Exception {
        Registered person = signUp();
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        String personBearer = bearerOf(person.email());

        mvc.perform(delete("/api/v1/admin/accounts/" + person.id()).header("Authorization", personBearer))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/admin/accounts/" + person.id()).header("Authorization", admin))
                .andExpect(status().isNoContent());

        // The row stays, with its real email and the status DELETED; every sign in has ended.
        JsonNode listed = listedAccount(admin, person.id());
        assertThat(listed.get("status").asString("")).isEqualTo("DELETED");
        assertThat(listed.get("email").asString("")).isEqualTo(person.email());
        assertThat(loginStatus(person.email(), TestAccounts.PASSWORD)).isEqualTo(401);
        mvc.perform(get("/api/v1/accounts/me").header("Authorization", personBearer)).andExpect(status().isUnauthorized());

        // The same email can register again, as a new account.
        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(TestAccounts.registrationJson(person.email(), TestAccounts.firstIndustryId(mvc))))
                .andExpect(status().isCreated());
        assertThat(loginStatus(person.email(), TestAccounts.PASSWORD)).isEqualTo(200);

        // A second delete, the admin account and an unknown id are 404s.
        mvc.perform(delete("/api/v1/admin/accounts/" + person.id()).header("Authorization", admin))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/admin/accounts/1").header("Authorization", admin)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/admin/accounts/999999").header("Authorization", admin)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/admin/accounts/" + person.id())).andExpect(status().isUnauthorized());
    }
}
