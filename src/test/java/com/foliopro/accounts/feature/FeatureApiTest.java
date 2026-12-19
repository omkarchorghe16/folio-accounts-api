package com.foliopro.accounts.feature;

import com.foliopro.accounts.TestAccounts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FeatureApiTest {

    @Autowired
    private MockMvc mvc;

    private String person() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        return "Bearer " + TestAccounts.login(mvc, email).get("accessToken").asText();
    }

    private String admin() throws Exception {
        return "Bearer " + TestAccounts.adminToken(mvc);
    }

    private String body(boolean enabled) {
        return "{\"isEnabled\":" + enabled + "}";
    }

    @Test
    void everyoneStartsWithAllPagesOnAndNeedsAToken() throws Exception {
        mvc.perform(get("/api/v1/accounts/features")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", person()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].key").value("dashboard"))
                .andExpect(jsonPath("$[0].isEnabled").value(true));
    }

    @Test
    void theAdminTurnsAPageOffAndOnForEveryone() throws Exception {
        String admin = admin();
        String someone = person();

        mvc.perform(put("/api/v1/admin/features/crypto").header("Authorization", admin)
                .contentType("application/json").content(body(false)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isEnabled").value(false));
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", someone))
                .andExpect(jsonPath("$[?(@.key=='crypto')].isEnabled").value(false));

        mvc.perform(put("/api/v1/admin/features/crypto").header("Authorization", admin)
                .contentType("application/json").content(body(true)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", someone))
                .andExpect(jsonPath("$[?(@.key=='crypto')].isEnabled").value(true));
    }

    @Test
    void peopleCannotChangeAPageAndUnknownKeysAreRefused() throws Exception {
        mvc.perform(put("/api/v1/admin/features/ipo").header("Authorization", person())
                .contentType("application/json").content(body(false))).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/admin/features/nope").header("Authorization", admin())
                .contentType("application/json").content(body(false))).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/admin/features/ipo").header("Authorization", admin())
                .contentType("application/json").content("{}")).andExpect(status().isBadRequest());
    }
}
