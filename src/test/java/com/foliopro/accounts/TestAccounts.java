package com.foliopro.accounts;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Builds requests the tests share. */
public final class TestAccounts {
    public static final String PASSWORD = "Sunrise2026";
    private static final ObjectMapper MAPPER = JsonMapper.builderWithJackson2Defaults().build();

    private TestAccounts() {
    }

    public static String newEmail() {
        return "person-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    /** A valid registration; the industry is the first one of the first sector. */
    public static String registrationJson(String email, long industryId) {
        return """
                {"firstName":"Asha","lastName":"Rao","email":"%s","password":"%s","dateOfBirth":"1990-05-17",
                 "countryCode":"US","stateCode":"CA","city":"San Jose","address":"1 Main Street",
                 "annualIncome":120000.50,"riskTolerance":60,"riskCapacity":40,
                 "retirementTargetAmount":2000000,"retirementTargetYear":2055,"currentYearTarget":30000,
                 "industryIds":[%d]}""".formatted(email, PASSWORD, industryId);
    }

    public static long firstIndustryId(MockMvc mvc) throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/registration/options")).andReturn();
        return MAPPER.readTree(result.getResponse().getContentAsString())
                .get("sectors").get(0).get("industries").get(0).get("id").asLong(0);
    }

    public static JsonNode register(MockMvc mvc, String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/registration").contentType("application/json")
                .content(registrationJson(email, firstIndustryId(mvc)))).andReturn();
        return MAPPER.readTree(result.getResponse().getContentAsString());
    }

    public static JsonNode login(MockMvc mvc, String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD))).andReturn();
        return MAPPER.readTree(result.getResponse().getContentAsString());
    }

    public static String adminToken(MockMvc mvc) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                .content("{\"username\":\"admin\",\"password\":\"admin\"}")).andReturn();
        return MAPPER.readTree(result.getResponse().getContentAsString()).get("accessToken").asString("");
    }
}
