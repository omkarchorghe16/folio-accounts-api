package com.foliopro.accounts.recovery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foliopro.accounts.RecordingEmailSender;
import com.foliopro.accounts.TestAccounts;
import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RecoveryApiTest {
    private static final String NEW_PASSWORD = "Moonrise2027";

    private final ObjectMapper mapper = new ObjectMapper();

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
        postJson("/api/v1/auth/refresh", "{\"refreshToken\":\"%s\"}".formatted(oldSession.get("refreshToken").asText()))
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
        String bearer = "Bearer " + TestAccounts.login(mvc, email).get("accessToken").asText();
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
        return "Bearer " + TestAccounts.login(mvc, email).get("accessToken").asText();
    }

    private ResultActions requestChange(String bearer, String newEmail, String password) throws Exception {
        return postAs("/api/v1/accounts/me/email", bearer, "{\"newEmail\":\"%s\",\"password\":\"%s\"}".formatted(newEmail, password));
    }

    private ResultActions confirm(String token) throws Exception {
        return postJson("/api/v1/auth/confirm-email", "{\"token\":\"%s\"}".formatted(token));
    }

    @Test
    void theEmailChangesOnlyWhenTheLinkSentToTheNewAddressIsOpened() throws Exception {
        String oldEmail = signUp();
        String newEmail = TestAccounts.newEmail();
        String bearer = bearerOf(oldEmail);

        requestChange(bearer, newEmail.toUpperCase(), TestAccounts.PASSWORD).andExpect(status().isAccepted());

        assertThat(accounts.findByEmail(oldEmail)).isPresent();
        assertThat(mail.to(newEmail)).hasSize(1);
        assertThat(mail.to(newEmail).get(0).text()).contains("/confirm-email?token=");
        assertThat(mail.to(oldEmail)).hasSize(1);
        assertThat(mail.to(oldEmail).get(0).text()).doesNotContain(newEmail).contains("***@");

        confirm(mail.tokenSentTo(newEmail)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(newEmail));

        assertThat(loginStatus(oldEmail, TestAccounts.PASSWORD)).isEqualTo(401);
        assertThat(loginStatus(newEmail, TestAccounts.PASSWORD)).isEqualTo(200);
        assertThat(mail.to(oldEmail)).hasSize(2);
        assertThat(mail.to(oldEmail).get(1).subject()).contains("was changed");
    }

    @Test
    void aConfirmationLinkWorksOnlyOnceAndAPasswordResetLinkIsNotOne() throws Exception {
        String oldEmail = signUp();
        String newEmail = TestAccounts.newEmail();
        requestChange(bearerOf(oldEmail), newEmail, TestAccounts.PASSWORD).andExpect(status().isAccepted());
        String token = mail.tokenSentTo(newEmail);

        confirm(token).andExpect(status().isOk());
        confirm(token).andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.token").exists());

        String other = signUp();
        forgot(other).andExpect(status().isAccepted());
        confirm(mail.tokenSentTo(other)).andExpect(status().isBadRequest());
    }

    @Test
    void theChangeNeedsTheRightPasswordAndANewUnusedAddress() throws Exception {
        String email = signUp();
        String taken = signUp();
        String bearer = bearerOf(email);

        requestChange(bearer, TestAccounts.newEmail(), "WrongPass1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.password").exists());
        requestChange(bearer, email, TestAccounts.PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.newEmail").value("This is already your email address"));
        requestChange(bearer, taken, TestAccounts.PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.newEmail").exists());
        requestChange(bearer, "no-at-sign", TestAccounts.PASSWORD).andExpect(status().isBadRequest());
        assertThat(mail.to(taken)).isEmpty();
    }

    @Test
    void anAddressTakenBeforeTheLinkIsOpenedIsRefused() throws Exception {
        String email = signUp();
        String wanted = TestAccounts.newEmail();
        requestChange(bearerOf(email), wanted, TestAccounts.PASSWORD).andExpect(status().isAccepted());
        String token = mail.tokenSentTo(wanted);
        TestAccounts.register(mvc, wanted);

        confirm(token).andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.token").exists());

        assertThat(accounts.findByEmail(email)).isPresent();
    }

    @Test
    void askingAgainClosesTheEarlierConfirmationLink() throws Exception {
        String email = signUp();
        String bearer = bearerOf(email);
        String first = TestAccounts.newEmail();
        String second = TestAccounts.newEmail();
        requestChange(bearer, first, TestAccounts.PASSWORD).andExpect(status().isAccepted());
        requestChange(bearer, second, TestAccounts.PASSWORD).andExpect(status().isAccepted());

        confirm(mail.tokenSentTo(first)).andExpect(status().isBadRequest());
        confirm(mail.tokenSentTo(second)).andExpect(status().isOk());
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
