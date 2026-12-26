package com.foliopro.accounts.account;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.foliopro.accounts.TestAccounts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProfileApiTest {

    private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired
    private MockMvc mvc;

    private record Person(String email, String access, String refresh) {
        String bearer() {
            return "Bearer " + access;
        }
    }

    private Person signUp() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        JsonNode tokens = TestAccounts.login(mvc, email);
        return new Person(email, tokens.get("accessToken").asString(""), tokens.get("refreshToken").asString(""));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String bearer, String body) throws Exception {
        MockHttpServletRequestBuilder builder = request.header("Authorization", bearer)
                .header("User-Agent", "Test Browser/1.0");
        if (body != null) {
            builder = builder.contentType("application/json").content(body);
        }
        return mvc.perform(builder);
    }

    private String profileJson(String firstName, String countryCode, String stateCode, long industryId) {
        return """
                {"firstName":"%s","lastName":"Rao","dateOfBirth":"1985-02-03","countryCode":"%s",%s
                 "city":"Pune","riskTolerance":80,"industryIds":[%d]}"""
                .formatted(firstName, countryCode, stateCode == null ? "" : "\"stateCode\":\"" + stateCode + "\",",
                        industryId);
    }

    @Test
    void aPersonChangesTheirProfileAndOptionalValuesLeftOutAreCleared() throws Exception {
        Person person = signUp();
        long industry = TestAccounts.firstIndustryId(mvc);

        send(put("/api/v1/accounts/me"), person.bearer(), profileJson("Meera", "IN", "MH", industry))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Meera"))
                .andExpect(jsonPath("$.email").value(person.email()))
                .andExpect(jsonPath("$.countryCode").value("IN"))
                .andExpect(jsonPath("$.stateName").value("Maharashtra"))
                .andExpect(jsonPath("$.city").value("Pune"))
                .andExpect(jsonPath("$.riskTolerance").value(80))
                .andExpect(jsonPath("$.annualIncome").doesNotExist())
                .andExpect(jsonPath("$.address").doesNotExist());
        send(get("/api/v1/accounts/me"), person.bearer(), null).andExpect(jsonPath("$.firstName").value("Meera"));
        send(get("/api/v1/accounts/me/activity"), person.bearer(), null)
                .andExpect(jsonPath("$.activity[0].event").value("PROFILE_UPDATED"));
    }

    @Test
    void profileChangesFollowTheSameRulesAsRegistration() throws Exception {
        Person person = signUp();
        long industry = TestAccounts.firstIndustryId(mvc);

        send(put("/api/v1/accounts/me"), person.bearer(), profileJson("Meera", "US", null, industry))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.stateCode").exists());
        send(put("/api/v1/accounts/me"), person.bearer(), profileJson("Meera", "GB", "XX", industry))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.stateCode").exists());
        send(put("/api/v1/accounts/me"), person.bearer(), profileJson("Meera", "ZZ", null, industry))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.countryCode").exists());
        send(put("/api/v1/accounts/me"), person.bearer(),
                profileJson("Meera", "GB", null, industry).replace("1985-02-03", "2015-01-01"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.dateOfBirth").exists());
        send(put("/api/v1/accounts/me"), person.bearer(),
                profileJson("Meera", "GB", null, industry).replace("\"industryIds\":[" + industry + "]",
                        "\"industryIds\":[]"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.investmentFocus", hasSize(0)));
    }

    @Test
    void changingThePasswordNeedsTheCurrentOneAndEndsEveryOtherSignIn() throws Exception {
        Person phone = signUp();
        JsonNode laptopTokens = TestAccounts.login(mvc, phone.email());
        String laptop = "Bearer " + laptopTokens.get("accessToken").asString("");
        String laptopRefresh = laptopTokens.get("refreshToken").asString("");

        send(post("/api/v1/accounts/me/password"), phone.bearer(),
                "{\"currentPassword\":\"wrong-password1\",\"newPassword\":\"Moonrise2027\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.currentPassword").exists());
        send(post("/api/v1/accounts/me/password"), phone.bearer(),
                "{\"currentPassword\":\"" + TestAccounts.PASSWORD + "\",\"newPassword\":\"short\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.newPassword").exists());
        send(post("/api/v1/accounts/me/password"), phone.bearer(),
                "{\"currentPassword\":\"" + TestAccounts.PASSWORD + "\",\"newPassword\":\"" + TestAccounts.PASSWORD
                        + "\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.newPassword").exists());

        send(post("/api/v1/accounts/me/password"), phone.bearer(),
                "{\"currentPassword\":\"" + TestAccounts.PASSWORD + "\",\"newPassword\":\"Moonrise2027\"}")
                .andExpect(status().isNoContent());

        // The device that changed it stays signed in; the other is signed out at once, tokens included.
        send(get("/api/v1/accounts/me"), phone.bearer(), null).andExpect(status().isOk());
        send(get("/api/v1/accounts/me"), laptop, null).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").contentType("application/json")
                .content("{\"refreshToken\":\"" + laptopRefresh + "\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"email\":\"" + phone.email() + "\",\"password\":\"" + TestAccounts.PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"email\":\"" + phone.email() + "\",\"password\":\"Moonrise2027\"}"))
                .andExpect(status().isOk());

        String events = send(get("/api/v1/accounts/me/activity?size=50"), phone.bearer(), null)
                .andReturn().getResponse().getContentAsString();
        assertThat(events).contains("PASSWORD_CHANGED", "PASSWORD_CHANGE_FAILED");
        assertThat(events).doesNotContain("Moonrise2027").doesNotContain(TestAccounts.PASSWORD);
    }

    @Test
    void sessionsAreListedMarkedCurrentAndEndedOneByOne() throws Exception {
        Person phone = signUp();
        JsonNode laptopTokens = TestAccounts.login(mvc, phone.email());
        String laptop = "Bearer " + laptopTokens.get("accessToken").asString("");

        JsonNode sessions = mapper.readTree(send(get("/api/v1/accounts/me/sessions"), phone.bearer(), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andReturn().getResponse().getContentAsString());
        String laptopSession = null;
        for (JsonNode session : sessions) {
            if (!session.get("current").asBoolean(false)) {
                laptopSession = session.get("id").asString("");
            }
        }
        assertThat(laptopSession).isNotNull();

        send(delete("/api/v1/accounts/me/sessions/" + laptopSession), phone.bearer(), null)
                .andExpect(status().isNoContent());
        send(get("/api/v1/accounts/me"), laptop, null).andExpect(status().isUnauthorized());
        send(get("/api/v1/accounts/me/sessions"), phone.bearer(), null).andExpect(jsonPath("$.length()").value(1));
        send(delete("/api/v1/accounts/me/sessions/" + laptopSession), phone.bearer(), null)
                .andExpect(status().isNotFound());
    }

    @Test
    void aPersonCannotEndSomeoneElsesSession() throws Exception {
        Person first = signUp();
        Person second = signUp();
        String firstSession = mapper.readTree(send(get("/api/v1/accounts/me/sessions"), first.bearer(), null)
                .andReturn().getResponse().getContentAsString()).get(0).get("id").asString("");

        send(delete("/api/v1/accounts/me/sessions/" + firstSession), second.bearer(), null)
                .andExpect(status().isNotFound());
        send(get("/api/v1/accounts/me"), first.bearer(), null).andExpect(status().isOk());
    }

    @Test
    void signingOutEndsTheSessionAtOnceAndIsLogged() throws Exception {
        Person person = signUp();

        mvc.perform(post("/api/v1/auth/logout").contentType("application/json")
                .content("{\"refreshToken\":\"" + person.refresh() + "\"}")).andExpect(status().isNoContent());

        send(get("/api/v1/accounts/me"), person.bearer(), null).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").contentType("application/json")
                .content("{\"refreshToken\":\"" + person.refresh() + "\"}")).andExpect(status().isUnauthorized());
        String fresh = "Bearer " + TestAccounts.login(mvc, person.email()).get("accessToken").asString("");
        send(get("/api/v1/accounts/me/activity"), fresh, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.activity[?(@.event=='LOGOUT')]").isNotEmpty())
                .andExpect(jsonPath("$.activity[?(@.event=='LOGIN_SUCCESS')]").isNotEmpty());
    }

    @Test
    void renewingASignInKeepsTheSession() throws Exception {
        Person person = signUp();
        String before = mapper.readTree(send(get("/api/v1/accounts/me/sessions"), person.bearer(), null)
                .andReturn().getResponse().getContentAsString()).get(0).get("id").asString("");

        String renewed = mvc.perform(post("/api/v1/auth/refresh").contentType("application/json")
                        .content("{\"refreshToken\":\"" + person.refresh() + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String newBearer = "Bearer " + mapper.readTree(renewed).get("accessToken").asString("");

        JsonNode after = mapper.readTree(send(get("/api/v1/accounts/me/sessions"), newBearer, null)
                .andExpect(jsonPath("$.length()").value(1)).andReturn().getResponse().getContentAsString());
        assertThat(after.get(0).get("id").asString("")).isEqualTo(before);
        assertThat(after.get(0).get("current").asBoolean(false)).isTrue();
    }

    @Test
    void failedAndBlockedSignInsAreLoggedForTheAdminWithoutTheEmailOrPassword() throws Exception {
        Person person = signUp();
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        for (int attempt = 0; attempt < 6; attempt++) {
            mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                    .content("{\"email\":\"" + person.email() + "\",\"password\":\"bad-password" + attempt + "\"}"));
        }
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"email\":\"nobody-" + System.nanoTime() + "@example.com\",\"password\":\"x-secret-1\"}"));

        String body = send(get("/api/v1/admin/activity?size=100"), admin, null).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).contains("LOGIN_FAILED", "LOGIN_BLOCKED", "Unknown email", "Wrong password");
        assertThat(body).doesNotContain(person.email()).doesNotContain("bad-password").doesNotContain("x-secret-1");
    }

    @Test
    void anAdminSeesEveryonesSessionsAndCanEndOne() throws Exception {
        Person person = signUp();
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        long accountId = mapper.readTree(send(get("/api/v1/accounts/me"), person.bearer(), null)
                .andReturn().getResponse().getContentAsString()).get("id").asLong(0);

        JsonNode sessions = mapper.readTree(send(get("/api/v1/admin/sessions"), admin, null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String sessionId = null;
        for (JsonNode session : sessions) {
            if (session.get("accountId").asLong(0) == accountId) {
                sessionId = session.get("id").asString("");
            }
        }
        assertThat(sessionId).isNotNull();

        send(delete("/api/v1/admin/sessions/" + sessionId), admin, null).andExpect(status().isNoContent());
        send(get("/api/v1/accounts/me"), person.bearer(), null).andExpect(status().isUnauthorized());
        send(get("/api/v1/admin/activity?accountId=" + accountId), admin, null)
                .andExpect(jsonPath("$.activity[?(@.event=='SESSION_ENDED')].detail").value("Ended by an admin"));
    }

    @Test
    void peopleCannotUseTheAdminActivityCalls() throws Exception {
        Person person = signUp();

        send(get("/api/v1/admin/activity"), person.bearer(), null).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/sessions")).andExpect(status().isUnauthorized());
    }

    @Test
    void theAdminHasAProfileAndSessionsLikeAnyone() throws Exception {
        String admin = "Bearer " + TestAccounts.adminToken(mvc);

        send(get("/api/v1/accounts/me"), admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@folio-pro.local"));
        send(get("/api/v1/accounts/me/sessions"), admin, null).andExpect(status().isOk());
    }

    @Test
    void deletingAnAccountKeepsItsDataButStopsEverySignIn() throws Exception {
        Person person = signUp();
        Person otherDevice = new Person(person.email(), TestAccounts.login(mvc, person.email()).get("accessToken").asString(""), null);

        send(delete("/api/v1/accounts/me"), person.bearer(), "{\"password\":\"Wrong1234\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.password").exists());
        send(get("/api/v1/accounts/me"), person.bearer(), null).andExpect(status().isOk());

        send(delete("/api/v1/accounts/me"), person.bearer(), "{\"password\":\"" + TestAccounts.PASSWORD + "\"}")
                .andExpect(status().isNoContent());

        // Every sign in of the account ended, and it cannot sign in or renew again; its email is free again.
        send(get("/api/v1/accounts/me"), person.bearer(), null).andExpect(status().isUnauthorized());
        send(get("/api/v1/accounts/me"), otherDevice.bearer(), null).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content("{\"email\":\"" + person.email() + "\",\"password\":\"" + TestAccounts.PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").contentType("application/json")
                        .content("{\"refreshToken\":\"" + person.refresh() + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(TestAccounts.registrationJson(person.email(), TestAccounts.firstIndustryId(mvc))))
                .andExpect(status().isCreated());
    }

    @Test
    void theAdminAccountCannotBeDeletedThisWay() throws Exception {
        send(delete("/api/v1/accounts/me"), "Bearer " + TestAccounts.adminToken(mvc), "{\"password\":\"anything1\"}")
                .andExpect(status().isForbidden());
    }
}
