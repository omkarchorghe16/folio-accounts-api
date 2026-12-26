package com.foliopro.accounts.admin;

import com.foliopro.accounts.TestAccounts;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminApiTest {

    private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private com.foliopro.accounts.RecordingEmailSender mail;

    private String admin() throws Exception {
        return "Bearer " + TestAccounts.adminToken(mvc);
    }

    @Test
    void adminPathsNeedAnAdminToken() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        String userToken = TestAccounts.login(mvc, email).get("accessToken").asString("");

        mvc.perform(get("/api/v1/admin/professions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/professions").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/accounts").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/professions").header("Authorization", admin())).andExpect(status().isOk());
    }

    @Test
    void anAdminAddsRenamesAndHidesAProfessionAndTheFormFollows() throws Exception {
        String name = "Astronomer " + System.nanoTime();
        String created = mvc.perform(post("/api/v1/admin/professions").header("Authorization", admin())
                        .contentType("application/json").content("{\"name\":\"" + name + "\",\"sortOrder\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isActive").value(true))
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong(0);
        mvc.perform(get("/api/v1/registration/options")).andExpect(content().string(containsString(name)));

        mvc.perform(post("/api/v1/admin/professions").header("Authorization", admin())
                        .contentType("application/json").content("{\"name\":\"" + name.toUpperCase() + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.name").exists());
        mvc.perform(put("/api/v1/admin/professions/" + id).header("Authorization", admin())
                        .contentType("application/json").content("{\"name\":\"" + name + " II\",\"isActive\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isActive").value(false));
        mvc.perform(get("/api/v1/registration/options")).andExpect(content().string(not(containsString(name))));
        mvc.perform(put("/api/v1/admin/professions/999999").header("Authorization", admin())
                        .contentType("application/json").content("{\"name\":\"x\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void anAdminAddsAnIndustryToASectorAndItAppearsInTheForm() throws Exception {
        String options = mvc.perform(get("/api/v1/registration/options")).andReturn().getResponse()
                .getContentAsString();
        long sectorId = mapper.readTree(options).get("sectors").get(0).get("id").asLong(0);
        String name = "Space tourism " + System.nanoTime();

        String created = mvc.perform(post("/api/v1/admin/industries").header("Authorization", admin())
                        .contentType("application/json")
                        .content("{\"sectorId\":" + sectorId + ",\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong(0);
        mvc.perform(get("/api/v1/registration/options")).andExpect(content().string(containsString(name)));

        mvc.perform(post("/api/v1/admin/industries").header("Authorization", admin())
                        .contentType("application/json")
                        .content("{\"sectorId\":" + sectorId + ",\"name\":\"" + name + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/admin/industries").header("Authorization", admin())
                        .contentType("application/json").content("{\"sectorId\":999999,\"name\":\"x\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/admin/industries/" + id).header("Authorization", admin())
                        .contentType("application/json")
                        .content("{\"sectorId\":" + sectorId + ",\"name\":\"" + name + "\",\"isActive\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isActive").value(false));
        mvc.perform(get("/api/v1/registration/options")).andExpect(content().string(not(containsString(name))));
        mvc.perform(get("/api/v1/admin/industries").header("Authorization", admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)));
    }

    @Test
    void theAccountListShowsNamesAndEmailButNoMoneyOrAddress() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);

        String body = mvc.perform(get("/api/v1/admin/accounts?size=100").header("Authorization", admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(content().string(containsString(email)))
                .andReturn().getResponse().getContentAsString();

        JsonNode tree = mapper.readTree(body);
        org.assertj.core.api.Assertions.assertThat(tree.get("accounts").get(0).has("annualIncome")).isFalse();
        org.assertj.core.api.Assertions.assertThat(tree.get("accounts").get(0).has("address")).isFalse();
        mvc.perform(get("/api/v1/admin/accounts?size=0").header("Authorization", admin()))
                .andExpect(status().isBadRequest());
    }

    private String newAdminJson(String username, String email, String password) {
        return "{\"username\":\"%s\",\"password\":\"%s\",\"firstName\":\"Second\",\"lastName\":\"Admin\",\"email\":\"%s\"}"
                .formatted(username, password, email);
    }

    @Test
    void anAdminAddsAnotherAdminWhoSignsInAndWhosePasswordCanBeReset() throws Exception {
        String username = "ops" + System.nanoTime();
        String email = username + "@example.com";
        String created = mvc.perform(post("/api/v1/admin/admins").header("Authorization", admin())
                        .contentType("application/json").content(newAdminJson(username, email, "Sunrise2026")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong(0);

        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                        .content("{\"username\":\"" + username.toUpperCase() + "\",\"password\":\"Sunrise2026\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
        mvc.perform(get("/api/v1/admin/admins").header("Authorization", admin()))
                .andExpect(status().isOk()).andExpect(content().string(containsString(username)))
                .andExpect(content().string(containsString("\"username\":\"admin\"")));

        mvc.perform(put("/api/v1/admin/admins/" + id + "/password").header("Authorization", admin())
                        .contentType("application/json").content("{\"newPassword\":\"Moonrise2027\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                        .content("{\"username\":\"" + username + "\",\"password\":\"Sunrise2026\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                        .content("{\"username\":\"" + username + "\",\"password\":\"Moonrise2027\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void anAdminAddedWithoutAPasswordGetsAnEmailWithALinkAndChoosesTheirOwn() throws Exception {
        String username = "invited" + System.nanoTime();
        String email = username + "@example.com";
        String body = "{\"username\":\"%s\",\"firstName\":\"New\",\"lastName\":\"Admin\",\"email\":\"%s\"}".formatted(username, email);
        String created = mvc.perform(post("/api/v1/admin/admins").header("Authorization", admin())
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong(0);

        assertThat(mail.to(email)).hasSize(1);
        String text = mail.to(email).get(0).text();
        assertThat(text).contains("Your username: " + username).contains("/reset-password?token=").doesNotContain("assword:");
        // Nobody can sign in before the admin chooses a password.
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                .content("{\"username\":\"" + username + "\",\"password\":\"Sunrise2026\"}")).andExpect(status().isUnauthorized());

        String token = mail.tokenSentTo(email);
        mvc.perform(post("/api/v1/auth/reset-password").contentType("application/json")
                .content("{\"token\":\"" + token + "\",\"newPassword\":\"Moonrise2027\"}")).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                        .content("{\"username\":\"" + username + "\",\"password\":\"Moonrise2027\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
        // The link works once.
        mvc.perform(post("/api/v1/auth/reset-password").contentType("application/json")
                .content("{\"token\":\"" + token + "\",\"newPassword\":\"Another2028x\"}")).andExpect(status().isBadRequest());

        // Sending again closes the earlier link and needs an admin.
        mvc.perform(post("/api/v1/admin/admins/" + id + "/invite").header("Authorization", admin())).andExpect(status().isAccepted());
        assertThat(mail.to(email)).hasSizeGreaterThan(1);
        String second = mail.tokenSentTo(email);
        assertThat(second).isNotEqualTo(token);
        mvc.perform(post("/api/v1/admin/admins/" + id + "/invite")).andExpect(status().isUnauthorized());
    }

    @Test
    void anInvitationIsNotAPersonsResetLinkAndAPersonCannotBeInvited() throws Exception {
        String email = TestAccounts.newEmail();
        JsonNode registered = TestAccounts.register(mvc, email);
        mvc.perform(post("/api/v1/admin/admins/" + registered.get("id").asLong(0) + "/invite").header("Authorization", admin()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/admin/admins/999999/invite").header("Authorization", admin())).andExpect(status().isNotFound());
    }

    @Test
    void addingAnAdminChecksTheFieldsAndRefusesATakenUsernameOrEmail() throws Exception {
        mvc.perform(post("/api/v1/admin/admins").header("Authorization", admin()).contentType("application/json")
                        .content(newAdminJson("a@b", "not-an-email", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.username").exists())
                .andExpect(jsonPath("$.details.password").exists())
                .andExpect(jsonPath("$.details.email").exists());
        mvc.perform(post("/api/v1/admin/admins").header("Authorization", admin()).contentType("application/json")
                        .content(newAdminJson("ADMIN", "other" + System.nanoTime() + "@example.com", "Sunrise2026")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.details.username").exists());
        mvc.perform(post("/api/v1/admin/admins").header("Authorization", admin()).contentType("application/json")
                        .content(newAdminJson("fresh" + System.nanoTime(), "admin@folio-pro.local", "Sunrise2026")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.details.email").exists());
        mvc.perform(post("/api/v1/admin/admins").header("Authorization", admin()).contentType("application/json")
                        .content(newAdminJson("long" + System.nanoTime(), "long" + System.nanoTime() + "@example.com",
                                "Aa1" + "é".repeat(35))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.password").exists());
    }

    @Test
    void passwordResetNeedsAnAdminTokenAndAnAdminId() throws Exception {
        String email = TestAccounts.newEmail();
        JsonNode registered = TestAccounts.register(mvc, email);
        String userToken = TestAccounts.login(mvc, email).get("accessToken").asString("");

        mvc.perform(post("/api/v1/admin/admins").header("Authorization", "Bearer " + userToken)
                        .contentType("application/json").content(newAdminJson("x" + System.nanoTime(), "x@example.com", "Sunrise2026")))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/admin/admins/" + registered.get("id").asLong(0) + "/password")
                        .header("Authorization", admin()).contentType("application/json")
                        .content("{\"newPassword\":\"Moonrise2027\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void anAdminChangesAnotherAdminsUsernameNameAndEmailButNotToOnesAlreadyTaken() throws Exception {
        String stamp = String.valueOf(System.nanoTime());
        String created = mvc.perform(post("/api/v1/admin/admins").header("Authorization", admin())
                        .contentType("application/json").content("{\"username\":\"editme" + stamp
                                + "\",\"firstName\":\"Old\",\"lastName\":\"Name\",\"email\":\"editme" + stamp + "@example.com\",\"password\":\"Sunrise2026\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong(0);
        String body = "{\"username\":\"renamed" + stamp + "\",\"firstName\":\"New\",\"lastName\":\"Person\",\"email\":\"Renamed" + stamp + "@Example.com\"}";
        mvc.perform(put("/api/v1/admin/admins/" + id).header("Authorization", admin()).contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("renamed" + stamp))
                .andExpect(jsonPath("$.firstName").value("New")).andExpect(jsonPath("$.email").value("renamed" + stamp + "@example.com"));
        // The new username signs in; the old one does not.
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                .content("{\"username\":\"renamed" + stamp + "\",\"password\":\"Sunrise2026\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                .content("{\"username\":\"editme" + stamp + "\",\"password\":\"Sunrise2026\"}")).andExpect(status().isUnauthorized());
        // Saving the same values again is fine; another account's username or email is not; blanks are refused.
        mvc.perform(put("/api/v1/admin/admins/" + id).header("Authorization", admin()).contentType("application/json").content(body))
                .andExpect(status().isOk());
        mvc.perform(put("/api/v1/admin/admins/" + id).header("Authorization", admin()).contentType("application/json")
                .content(body.replace("renamed" + stamp + "\"", "admin\""))).andExpect(status().isConflict());
        String taken = TestAccounts.newEmail();
        TestAccounts.register(mvc, taken);
        mvc.perform(put("/api/v1/admin/admins/" + id).header("Authorization", admin()).contentType("application/json")
                .content(body.replace("Renamed" + stamp + "@Example.com", taken))).andExpect(status().isConflict());
        mvc.perform(put("/api/v1/admin/admins/" + id).header("Authorization", admin()).contentType("application/json")
                .content(body.replace("\"New\"", "\" \""))).andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/admin/admins/999999").header("Authorization", admin()).contentType("application/json").content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void thePeopleListFindsByNameOrEmailAndPages() throws Exception {
        String stamp = "zq" + System.nanoTime();
        String email = stamp + "@example.com";
        TestAccounts.register(mvc, email);
        mvc.perform(get("/api/v1/admin/accounts").param("q", stamp.toUpperCase()).header("Authorization", admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.accounts[0].email").value(email));
        mvc.perform(get("/api/v1/admin/accounts").param("q", "no-such-" + stamp).header("Authorization", admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/v1/admin/accounts").param("size", "1").header("Authorization", admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accounts.length()").value(1));
    }

    @Test
    void anAdminSwitchesAnotherAdminOffAndOnButNeverItselfOrTheLastOne() throws Exception {
        String username = "second" + System.nanoTime();
        String created = mvc.perform(post("/api/v1/admin/admins").header("Authorization", admin())
                        .contentType("application/json").content("{\"username\":\"" + username
                                + "\",\"firstName\":\"Second\",\"lastName\":\"Admin\",\"email\":\"" + username
                                + "@example.com\",\"password\":\"Sunrise2026\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong(0);
        String signIn = "{\"username\":\"" + username + "\",\"password\":\"Sunrise2026\"}";
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json").content(signIn)).andExpect(status().isOk());

        mvc.perform(post("/api/v1/admin/admins/" + id + "/disable").header("Authorization", admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DISABLED"));
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json").content(signIn))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/admin/admins/" + id + "/disable").header("Authorization", admin()))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/admin/admins/" + id + "/enable").header("Authorization", admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json").content(signIn)).andExpect(status().isOk());

        // The admin who asks cannot switch themselves off.
        mvc.perform(post("/api/v1/admin/admins/1/disable").header("Authorization", admin()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.admin").exists());
        // A person's token is refused.
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        String userToken = TestAccounts.login(mvc, email).get("accessToken").asString("");
        mvc.perform(post("/api/v1/admin/admins/" + id + "/disable").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }
}
