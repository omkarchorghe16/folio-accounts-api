package com.foliopro.accounts.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.foliopro.accounts.TestAccounts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {

    @Autowired
    private MockMvc mvc;

    private String loginBody(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private String refreshBody(String token) {
        return "{\"refreshToken\":\"%s\"}".formatted(token);
    }

    @Test
    void signInGivesTokensAndTheTokenOpensOnlyTheOwnersAccount() throws Exception {
        String email = TestAccounts.newEmail();
        JsonNode registered = TestAccounts.register(mvc, email);
        JsonNode tokens = TestAccounts.login(mvc, email.toUpperCase());

        assertThat(tokens.get("tokenType").asText()).isEqualTo("Bearer");
        assertThat(tokens.get("role").asText()).isEqualTo("USER");
        assertThat(tokens.get("accountId").asLong()).isEqualTo(registered.get("id").asLong());
        assertThat(tokens.get("expiresInSeconds").asLong()).isEqualTo(900);
        mvc.perform(get("/api/v1/accounts/me").header("Authorization", "Bearer " + tokens.get("accessToken").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(registered.get("id").asLong()))
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void anotherPersonsTokenShowsThatPersonsAccountNeverTheFirst() throws Exception {
        String first = TestAccounts.newEmail();
        String second = TestAccounts.newEmail();
        TestAccounts.register(mvc, first);
        TestAccounts.register(mvc, second);
        JsonNode secondTokens = TestAccounts.login(mvc, second);

        mvc.perform(get("/api/v1/accounts/me")
                        .header("Authorization", "Bearer " + secondTokens.get("accessToken").asText()))
                .andExpect(jsonPath("$.email").value(second));
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameAnswer() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);

        String wrongPassword = mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content(loginBody(email, "WrongPass1")))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknownEmail = mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content(loginBody(TestAccounts.newEmail(), "WrongPass1")))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        assertThat(strip(wrongPassword)).isEqualTo(strip(unknownEmail));
        assertThat(wrongPassword).contains("Email or password is not correct");
    }

    private static String strip(String body) {
        return body.replaceAll("\"timestamp\":\"[^\"]*\",?", "");
    }

    @Test
    void afterFiveWrongPasswordsEvenTheRightPasswordIsRefusedWith429AndRetryAfter() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        for (int attempt = 0; attempt < 5; attempt++) {
            mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                    .content(loginBody(email, "WrongPass1"))).andExpect(status().isUnauthorized());
        }

        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content(loginBody(email, TestAccounts.PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void aRefreshTokenWorksOnceThenGivesAFreshPair() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        String refreshToken = TestAccounts.login(mvc, email).get("refreshToken").asText();

        String renewed = mvc.perform(post("/api/v1/auth/refresh").contentType("application/json")
                        .content(refreshBody(refreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(post("/api/v1/auth/refresh").contentType("application/json").content(refreshBody(refreshToken)))
                .andExpect(status().isUnauthorized());

        String newRefreshToken = new com.fasterxml.jackson.databind.ObjectMapper().readTree(renewed)
                .get("refreshToken").asText();
        assertThat(newRefreshToken).isNotEqualTo(refreshToken);
        mvc.perform(post("/api/v1/auth/refresh").contentType("application/json")
                        .content(refreshBody(newRefreshToken)))
                .andExpect(status().isOk());
    }

    @Test
    void logoutEndsTheRefreshTokenAndAnUnknownOneIsIgnored() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        String refreshToken = TestAccounts.login(mvc, email).get("refreshToken").asText();

        mvc.perform(post("/api/v1/auth/logout").contentType("application/json").content(refreshBody(refreshToken)))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/logout").contentType("application/json").content(refreshBody("unknown")))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/refresh").contentType("application/json").content(refreshBody(refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anAccountPathNeedsAValidToken() throws Exception {
        mvc.perform(get("/api/v1/accounts/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/accounts/me").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/accounts/me").header("Authorization", "Basic abc"))
                .andExpect(status().isUnauthorized());
        mvc.perform(options("/api/v1/accounts/me").header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk());
    }

    @Test
    void theAdminSignsInAndAWrongAdminPasswordIsRefused() throws Exception {
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                        .content("{\"username\":\"admin\",\"password\":\"admin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.refreshToken").exists())
                .andExpect(jsonPath("$.accountId").value(org.hamcrest.Matchers.greaterThan(0)));
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                        .content("{\"username\":\"admin\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicKeysAreAJwkSetWithoutThePrivatePart() throws Exception {
        mvc.perform(get("/api/v1/auth/jwks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].alg").value("RS256"))
                .andExpect(content().string(not(containsString("\"d\""))));
    }

    @Test
    void requestsGetAnIdThatIsReturnedInTheHeader() throws Exception {
        mvc.perform(get("/api/v1/registration/options").header("X-Request-ID", "abc-123"))
                .andExpect(header().string("X-Request-ID", "abc-123"));
        mvc.perform(get("/api/v1/registration/options").header("X-Request-ID", "bad id\nwith lines"))
                .andExpect(header().exists("X-Request-ID"));
    }
}
