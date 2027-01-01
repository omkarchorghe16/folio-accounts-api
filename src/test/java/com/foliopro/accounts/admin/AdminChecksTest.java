package com.foliopro.accounts.admin;

import com.foliopro.accounts.TestAccounts;
import com.foliopro.accounts.admin.check.AdminCheckRunRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminChecksTest {
    private static final String CHECKS = "/api/v1/admin/checks";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AdminCheckRunRepository runs;

    @AfterEach
    void forgetTheRuns() {
        runs.deleteAll();
    }

    @Test
    void savesTheLastRunOfACheckAndWritesOverIt() throws Exception {
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        mvc.perform(get(CHECKS).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[1].check").value("NEWS_SERVICE_HEALTH"))
                .andExpect(jsonPath("$[1].lastRunAt").doesNotExist());

        save(admin, "NEWS_SERVICE_HEALTH", "{\"passed\":true}").andExpect(status().isOk()).andExpect(jsonPath("$.lastRunOk").value(true));
        save(admin, "NEWS_SERVICE_HEALTH", "{\"passed\":false}").andExpect(status().isOk());

        mvc.perform(get(CHECKS).header("Authorization", admin))
                .andExpect(jsonPath("$[1].lastRunAt").isNotEmpty())
                .andExpect(jsonPath("$[1].lastRunOk").value(false))
                .andExpect(jsonPath("$[2].lastRunAt").doesNotExist());
    }

    @Test
    void refusesAnUnknownCheckAMissingResultAndAnyoneButAnAdmin() throws Exception {
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        save(admin, "SOMETHING", "{\"passed\":true}").andExpect(status().isBadRequest());
        save(admin, "WATCHLIST_SERVICE", "{}").andExpect(status().isBadRequest());
        mvc.perform(get(CHECKS)).andExpect(status().isUnauthorized());
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        String user = "Bearer " + TestAccounts.login(mvc, email).get("accessToken").asString("");
        save(user, "WATCHLIST_SERVICE", "{\"passed\":true}").andExpect(status().isForbidden());
    }

    private ResultActions save(String token, String check, String body) throws Exception {
        return mvc.perform(put(CHECKS + "/" + check).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
