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
}
