package com.foliopro.accounts.recovery;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.foliopro.accounts.RecordingEmailSender;
import com.foliopro.accounts.TestAccounts;
import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RecoveryApiTest {
    private static final String NEW_PASSWORD = "Moonrise2027";

    private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private RecordingEmailSender mail;
    @Autowired
    private AccountRepository accounts;
    @Autowired
    private AccountTokenRepository tokens;

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType("application/json").content(json));
    }

    private ResultActions postAs(String path, String bearer, String json) throws Exception {
        return mvc.perform(post(path).header("Authorization", bearer).contentType("application/json").content(json));
    }

    private ResultActions forgot(String email) throws Exception {
        return postJson("/api/v1/auth/forgot-password", "{\"email\":\"%s\"}".formatted(email));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return postJson("/api/v1/auth/reset-password", "{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(token, password));
    }

    private int loginStatus(String email, String password) throws Exception {
        return postJson("/api/v1/auth/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password))
                .andReturn().getResponse().getStatus();
    }

    private String signUp() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        return email;
    }

    @Test
    void forgotPasswordAnswersTheSameForAnUnknownAddressAndSendsNothing() throws Exception {
        String stranger = TestAccounts.newEmail();

        forgot(stranger).andExpect(status().isAccepted());

        assertThat(mail.to(stranger)).isEmpty();
    }

    @Test
    void aPersonResetsTheirPasswordWithTheEmailedLinkAndEveryOldSignInEnds() throws Exception {
        String email = signUp();
        JsonNode oldSession = TestAccounts.login(mvc, email);

        forgot(email.toUpperCase()).andExpect(status().isAccepted());
        String token = mail.tokenSentTo(email);
        assertThat(mail.to(email).get(0).text()).contains("/reset-password?token=" + token).contains("60 minutes");

        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());

        assertThat(loginStatus(email, TestAccounts.PASSWORD)).isEqualTo(401);
        assertThat(loginStatus(email, NEW_PASSWORD)).isEqualTo(200);
        postJson("/api/v1/auth/refresh", "{\"refreshToken\":\"%s\"}".formatted(oldSession.get("refreshToken").asString("")))
                .andExpect(status().isUnauthorized());
        assertThat(mail.to(email)).hasSize(2);
        assertThat(mail.to(email).get(1).subject()).contains("password was changed");
    }

    @Test
    void aResetLinkWorksOnlyOnce() throws Exception {
        String email = signUp();
        forgot(email).andExpect(status().isAccepted());
        String token = mail.tokenSentTo(email);

        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());

        reset(token, "Another2028x").andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.token").exists());
        assertThat(loginStatus(email, "Another2028x")).isEqualTo(401);
    }

    @Test
    void askingAgainClosesTheEarlierLink() throws Exception {
        String email = signUp();
        forgot(email).andExpect(status().isAccepted());
        String first = mail.tokenSentTo(email);
        forgot(email).andExpect(status().isAccepted());
        String second = mail.tokenSentTo(email);

        reset(first, NEW_PASSWORD).andExpect(status().isBadRequest());
        reset(second, NEW_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void anUnknownOrExpiredLinkIsRefusedWithoutSayingWhich() throws Exception {
        String email = signUp();
        Account account = accounts.findByEmail(email).orElseThrow();
        Instant longAgo = Instant.parse("2020-01-01T00:00:00Z");
        tokens.save(new AccountToken(account.getId(), AccountToken.PASSWORD_RESET, RecoveryTokens.hash("expired-token"), null,
                longAgo, longAgo.plusSeconds(3600)));

        reset("expired-token", NEW_PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.token").value(PasswordRecoveryService.EXPIRED));
        reset("never-issued", NEW_PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.token").value(PasswordRecoveryService.EXPIRED));
    }

    @Test
    void aWeakNewPasswordIsRefusedAndTheLinkStillWorks() throws Exception {
        String email = signUp();
        forgot(email).andExpect(status().isAccepted());
        String token = mail.tokenSentTo(email);

        reset(token, "short1").andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.newPassword").exists());
        reset(token, "onlyletters").andExpect(status().isBadRequest());

        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void theAdminAccountAndADeletedAccountGetNoResetLink() throws Exception {
        String adminEmail = accounts.findAll().stream().filter(a -> "ADMIN".equals(a.getRole())).findFirst().orElseThrow().getEmail();
        forgot(adminEmail).andExpect(status().isAccepted());
        assertThat(mail.to(adminEmail)).isEmpty();

        String email = signUp();
        String bearer = "Bearer " + TestAccounts.login(mvc, email).get("accessToken").asString("");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/accounts/me")
                .header("Authorization", bearer).contentType("application/json")
                .content("{\"password\":\"%s\"}".formatted(TestAccounts.PASSWORD))).andExpect(status().isNoContent());
        forgot(email).andExpect(status().isAccepted());
        assertThat(mail.to(email)).isEmpty();
    }

    @Test
    void tooManyRequestsForOneAddressAreRefusedWhetherOrNotItHasAnAccount() throws Exception {
        String email = TestAccounts.newEmail();
        for (int i = 0; i < 5; i++) {
            forgot(email).andExpect(status().isAccepted());
        }

        forgot(email).andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
    }

    @Test
    void aBadEmailAddressIsRefusedByTheForm() throws Exception {
        postJson("/api/v1/auth/forgot-password", "{\"email\":\"not-an-email\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.email").exists());
    }

    // ---- changing the email address ----

    private String bearerOf(String email) throws Exception {
        return "Bearer " + TestAccounts.login(mvc, email).get("accessToken").asString("");
    }

    private ResultActions changeEmail(String bearer, String newEmail, String password) throws Exception {
        return postAs("/api/v1/accounts/me/email", bearer, "{\"newEmail\":\"%s\",\"password\":\"%s\"}".formatted(newEmail, password));
    }

    private ResultActions confirm(String token) throws Exception {
        return postJson("/api/v1/auth/confirm-email", "{\"token\":\"%s\"}".formatted(token));
    }

    /** A link of the older way (an email to confirm), put in the table as it was then. */
    private String olderLink(String accountEmail, String newEmail) {
        String token = RecoveryTokens.newToken();
        Instant now = Instant.now();
        tokens.save(new AccountToken(accounts.findByEmail(accountEmail).orElseThrow().getId(), AccountToken.EMAIL_CHANGE,
                RecoveryTokens.hash(token), newEmail, now, now.plusSeconds(3600)));
        return token;
    }

    @Test
    void theEmailChangesAtOnceWithThePasswordAndNothingIsSent() throws Exception {
        String oldEmail = signUp();
        String newEmail = TestAccounts.newEmail();
        String bearer = bearerOf(oldEmail);

        changeEmail(bearer, newEmail.toUpperCase(), TestAccounts.PASSWORD)
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(newEmail));

        assertThat(accounts.findByEmail(oldEmail)).isEmpty();
        assertThat(loginStatus(oldEmail, TestAccounts.PASSWORD)).isEqualTo(401);
        assertThat(loginStatus(newEmail, TestAccounts.PASSWORD)).isEqualTo(200);
        assertThat(mail.to(newEmail)).isEmpty();
        assertThat(mail.to(oldEmail)).isEmpty();
        mvc.perform(get("/api/v1/accounts/me").header("Authorization", bearer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(newEmail));
    }

    @Test
    void theChangeNeedsTheRightPasswordAndANewUnusedAddress() throws Exception {
        String email = signUp();
        String taken = signUp();
        String bearer = bearerOf(email);

        changeEmail(bearer, TestAccounts.newEmail(), "WrongPass1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.password").exists());
        changeEmail(bearer, email, TestAccounts.PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.newEmail").value("This is already your email address"));
        changeEmail(bearer, taken, TestAccounts.PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.newEmail").exists());
        changeEmail(bearer, "no-at-sign", TestAccounts.PASSWORD).andExpect(status().isBadRequest());
        assertThat(accounts.findByEmail(email)).isPresent();
    }

    @Test
    void anOlderConfirmationLinkStillWorksOnceAndAPasswordResetLinkIsNotOne() throws Exception {
        String oldEmail = signUp();
        String newEmail = TestAccounts.newEmail();
        String token = olderLink(oldEmail, newEmail);

        confirm(token).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(newEmail));
        confirm(token).andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.token").exists());
        assertThat(loginStatus(newEmail, TestAccounts.PASSWORD)).isEqualTo(200);

        String other = signUp();
        forgot(other).andExpect(status().isAccepted());
        confirm(mail.tokenSentTo(other)).andExpect(status().isBadRequest());
    }

    @Test
    void anOlderLinkIsRefusedWhenTheAddressWasTakenMeanwhileOrTheEmailChangedAtOnce() throws Exception {
        String email = signUp();
        String wanted = TestAccounts.newEmail();
        String taken = olderLink(email, wanted);
        TestAccounts.register(mvc, wanted);
        confirm(taken).andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.token").exists());

        String person = signUp();
        String pending = olderLink(person, TestAccounts.newEmail());
        changeEmail(bearerOf(person), TestAccounts.newEmail(), TestAccounts.PASSWORD).andExpect(status().isOk());
        confirm(pending).andExpect(status().isBadRequest());
    }

    @Test
    void changingTheEmailNeedsASignIn() throws Exception {
        postJson("/api/v1/accounts/me/email", "{\"newEmail\":\"a@example.com\",\"password\":\"x\"}")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void maskHidesMostOfTheAddress() {
        assertThat(EmailChangeService.mask("asha@example.com")).isEqualTo("a***@example.com");
        assertThat(EmailChangeService.mask("a@example.com")).isEqualTo("a@example.com");
    }
}
