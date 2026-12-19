package com.foliopro.accounts.admin;

import com.foliopro.accounts.TestAccounts;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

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

    private final ObjectMapper mapper = new ObjectMapper();

    @Autowired
    private MockMvc mvc;

    private String admin() throws Exception {
        return "Bearer " + TestAccounts.adminToken(mvc);
    }

    @Test
    void adminPathsNeedAnAdminToken() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        String userToken = TestAccounts.login(mvc, email).get("accessToken").asText();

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
        long id = mapper.readTree(created).get("id").asLong();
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
        long sectorId = mapper.readTree(options).get("sectors").get(0).get("id").asLong();
        String name = "Space tourism " + System.nanoTime();

        String created = mvc.perform(post("/api/v1/admin/industries").header("Authorization", admin())
                        .contentType("application/json")
                        .content("{\"sectorId\":" + sectorId + ",\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong();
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
        long id = mapper.readTree(created).get("id").asLong();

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
        String userToken = TestAccounts.login(mvc, email).get("accessToken").asText();

        mvc.perform(post("/api/v1/admin/admins").header("Authorization", "Bearer " + userToken)
                        .contentType("application/json").content(newAdminJson("x" + System.nanoTime(), "x@example.com", "Sunrise2026")))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/admin/admins/" + registered.get("id").asLong() + "/password")
                        .header("Authorization", admin()).contentType("application/json")
                        .content("{\"newPassword\":\"Moonrise2027\"}"))
                .andExpect(status().isNotFound());
    }
}
