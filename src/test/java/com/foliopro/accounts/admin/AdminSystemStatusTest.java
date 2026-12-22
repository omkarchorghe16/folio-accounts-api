package com.foliopro.accounts.admin;

import com.foliopro.accounts.TestAccounts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"app.monitoring.portfolio-url=http://localhost:1", "app.monitoring.market-feed-url=http://localhost:1",
        "app.monitoring.accounts-url=http://localhost:1", "app.monitoring.prometheus-url=", "app.monitoring.timeout-millis=300"})
@AutoConfigureMockMvc
class AdminSystemStatusTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void onlyAnAdminSeesTheStatus() throws Exception {
        mvc.perform(get("/api/v1/admin/system/status")).andExpect(status().isUnauthorized());
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        String userToken = TestAccounts.login(mvc, email).get("accessToken").asText();
        mvc.perform(get("/api/v1/admin/system/status").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void aServiceThatDoesNotAnswerIsDownAndTheDatabaseIsCounted() throws Exception {
        mvc.perform(get("/api/v1/admin/system/status").header("Authorization", "Bearer " + TestAccounts.adminToken(mvc)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.services", hasSize(3)))
                .andExpect(jsonPath("$.services[0].service").value("folio-accounts-api"))
                .andExpect(jsonPath("$.services[0].status").value("DOWN"))
                .andExpect(jsonPath("$.services[2].status").value("DOWN"))
                .andExpect(jsonPath("$.prometheusAvailable").value(false))
                .andExpect(jsonPath("$.usage.accountsByStatus.ACTIVE").isNumber())
                .andExpect(jsonPath("$.usage.signInsLast24Hours").isNumber());
    }

    @Test
    void onlyAnAdminSeesTheAiNumbersAndTheRangeIsChecked() throws Exception {
        mvc.perform(get("/api/v1/admin/system/ai")).andExpect(status().isUnauthorized());
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        String userToken = TestAccounts.login(mvc, email).get("accessToken").asText();
        mvc.perform(get("/api/v1/admin/system/ai").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        mvc.perform(get("/api/v1/admin/system/ai").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.range").value("24h"))
                .andExpect(jsonPath("$.prometheusAvailable").value(false))
                .andExpect(jsonPath("$.providers", hasSize(0)));
        mvc.perform(get("/api/v1/admin/system/ai").param("range", "1h] or vector(1) #").header("Authorization", admin))
                .andExpect(status().isBadRequest());
    }
}
