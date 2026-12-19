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
    void theAdminChoosesPagesPerRole() throws Exception {
        String admin = admin();
        String someone = person();

        mvc.perform(put("/api/v1/admin/features/crypto/roles/USER").header("Authorization", admin)
                .contentType("application/json").content(body(false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.key=='crypto')].access.USER").value(false))
                .andExpect(jsonPath("$[?(@.key=='crypto')].access.ADMIN").value(true));
        // Users lose it at once; the admin keeps it.
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", someone))
                .andExpect(jsonPath("$[?(@.key=='crypto')].isEnabled").value(false));
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.key=='crypto')].isEnabled").value(true));

        mvc.perform(put("/api/v1/admin/features/crypto/roles/ADMIN").header("Authorization", admin)
                .contentType("application/json").content(body(false))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.key=='crypto')].isEnabled").value(false));

        for (String role : new String[] {"USER", "ADMIN"}) {
            mvc.perform(put("/api/v1/admin/features/crypto/roles/" + role).header("Authorization", admin)
                    .contentType("application/json").content(body(true))).andExpect(status().isOk());
        }
        mvc.perform(get("/api/v1/admin/features").header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[?(@.key=='crypto')].access.USER").value(true));
    }

    @Test
    void pagesWithMarketsHaveASwitchPerRoleAndMarketThatReachesThePeopleOfTheRole() throws Exception {
        String admin = admin();
        String someone = person();
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", someone))
                .andExpect(jsonPath("$[?(@.key=='ipo')].usEnabled").value(true))
                .andExpect(jsonPath("$[?(@.key=='ipo')].indiaEnabled").value(true))
                .andExpect(jsonPath("$[?(@.key=='ipo')].markets[*]", org.hamcrest.Matchers.contains("US", "INDIA")))
                .andExpect(jsonPath("$[?(@.key=='mutual-funds')].markets[*]", org.hamcrest.Matchers.contains("INDIA")));

        mvc.perform(put("/api/v1/admin/features/ipo/roles/USER/markets/US").header("Authorization", admin)
                .contentType("application/json").content(body(false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.key=='ipo')].markets[*]", org.hamcrest.Matchers.contains("US", "INDIA")))
                .andExpect(jsonPath("$[?(@.key=='ipo')].marketAccess.US.USER").value(false))
                .andExpect(jsonPath("$[?(@.key=='ipo')].marketAccess.US.ADMIN").value(true))
                .andExpect(jsonPath("$[?(@.key=='ipo')].marketAccess.INDIA.USER").value(true))
                .andExpect(jsonPath("$[?(@.key=='ipo')].access.USER").value(true));
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", someone))
                .andExpect(jsonPath("$[?(@.key=='ipo')].usEnabled").value(false))
                .andExpect(jsonPath("$[?(@.key=='ipo')].indiaEnabled").value(true))
                .andExpect(jsonPath("$[?(@.key=='ipo')].isEnabled").value(true));
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.key=='ipo')].usEnabled").value(true));

        // The page switch and the market switch are separate: turning the page off keeps the market choice.
        mvc.perform(put("/api/v1/admin/features/ipo/roles/USER").header("Authorization", admin)
                .contentType("application/json").content(body(false))).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.key=='ipo')].marketAccess.US.USER").value(false));

        for (String path : new String[] {"/roles/USER", "/roles/USER/markets/US"}) {
            mvc.perform(put("/api/v1/admin/features/ipo" + path).header("Authorization", admin)
                    .contentType("application/json").content(body(true))).andExpect(status().isOk());
        }
    }

    @Test
    void aPageHasOnlyTheMarketsItShowsAndBadMarketsAreRefused() throws Exception {
        String admin = admin();
        mvc.perform(get("/api/v1/admin/features").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.key=='mutual-funds')].markets[*]", org.hamcrest.Matchers.contains("INDIA")))
                .andExpect(jsonPath("$[?(@.key=='crypto')].markets[*]", org.hamcrest.Matchers.empty()))
                .andExpect(jsonPath("$[?(@.key=='watchlist-us')].markets[*]", org.hamcrest.Matchers.empty()));
        mvc.perform(put("/api/v1/admin/features/mutual-funds/roles/USER/markets/US").header("Authorization", admin)
                .contentType("application/json").content(body(false)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.market").exists());
        mvc.perform(put("/api/v1/admin/features/crypto/roles/USER/markets/INDIA").header("Authorization", admin)
                .contentType("application/json").content(body(false))).andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/admin/features/nope/roles/USER/markets/US").header("Authorization", admin)
                .contentType("application/json").content(body(false))).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/admin/features/ipo/roles/USER/markets/MARS").header("Authorization", admin)
                .contentType("application/json").content(body(false))).andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/admin/features/ipo/roles/USER/markets/US").header("Authorization", person())
                .contentType("application/json").content(body(false))).andExpect(status().isForbidden());
        // A page with no India part reports India as on for the caller, so the web app never hides it.
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", person()))
                .andExpect(jsonPath("$[?(@.key=='crypto')].usEnabled").value(true))
                .andExpect(jsonPath("$[?(@.key=='crypto')].indiaEnabled").value(true));
    }

    @Test
    void peopleCannotChangeAPageAndBadKeysOrRolesAreRefused() throws Exception {
        mvc.perform(put("/api/v1/admin/features/ipo/roles/USER").header("Authorization", person())
                .contentType("application/json").content(body(false))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/features").header("Authorization", person())).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/admin/features/nope/roles/USER").header("Authorization", admin())
                .contentType("application/json").content(body(false))).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/admin/features/ipo/roles/BOSS").header("Authorization", admin())
                .contentType("application/json").content(body(false))).andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/admin/features/ipo/roles/USER").header("Authorization", admin())
                .contentType("application/json").content("{}")).andExpect(status().isBadRequest());
    }
}
