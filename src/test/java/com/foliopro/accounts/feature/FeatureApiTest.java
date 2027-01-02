package com.foliopro.accounts.feature;

import com.foliopro.accounts.TestAccounts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FeatureApiTest {

    /** 12 pages, one part of a page and the website links. */
    private static final int LINKS = 25;
    private static final int SWITCHES = 13 + LINKS;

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
                .andExpect(jsonPath("$.length()").value(SWITCHES))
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
                .andExpect(jsonPath("$.length()").value(SWITCHES))
                .andExpect(jsonPath("$[?(@.key=='crypto')].access.USER").value(true));
    }

    @Test
    void comparingMoreThanTwoIsForAdminsUntilAnAdminOpensItForUsers() throws Exception {
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", person()))
                .andExpect(jsonPath("$[?(@.key=='compare')].isEnabled").value(true))
                .andExpect(jsonPath("$[?(@.key=='compare-more')].isEnabled").value(false));
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", admin()))
                .andExpect(jsonPath("$[?(@.key=='compare-more')].isEnabled").value(true));
    }

    @Test
    void aWebsiteLinkIsOnForEveryoneAndCanBeSwitchedOffForOneRole() throws Exception {
        String admin = admin();
        String someone = person();
        for (String token : new String[] {admin, someone}) {
            listFor("WEB", token)
                    .andExpect(jsonPath("$[?(@.key=~/link-.*/ && @.isEnabled==true)]", org.hamcrest.Matchers.hasSize(LINKS)));
        }
        try {
            changeFor("WEB", admin, "{\"key\":\"link-fund-groww\",\"role\":\"USER\",\"isEnabled\":false}").andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.key=='link-fund-groww')].access.USER").value(false))
                    .andExpect(jsonPath("$[?(@.key=='link-fund-groww')].access.ADMIN").value(true));
            listFor("WEB", someone).andExpect(jsonPath("$[?(@.key=='link-fund-groww')].isEnabled").value(false));
            listFor("WEB", admin).andExpect(jsonPath("$[?(@.key=='link-fund-groww')].isEnabled").value(true));
        } finally {
            changeFor("WEB", admin, "{\"key\":\"link-fund-groww\",\"role\":\"USER\",\"isEnabled\":true}").andExpect(status().isOk());
        }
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

    @Test
    void oneSubmitChangesOnlyTheSwitchesNamedAndAllOrNone() throws Exception {
        String admin = admin();
        String someone = person();
        String batch = "{\"changes\":["
                + "{\"key\":\"crypto\",\"role\":\"USER\",\"isEnabled\":false},"
                + "{\"key\":\"ipo\",\"role\":\"USER\",\"indiaEnabled\":false}]}";
        mvc.perform(put("/api/v1/admin/features").header("Authorization", admin).contentType("application/json").content(batch))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.key=='crypto')].access.USER").value(false))
                .andExpect(jsonPath("$[?(@.key=='crypto')].access.ADMIN").value(true))
                // The switches that were not named keep their value.
                .andExpect(jsonPath("$[?(@.key=='ipo')].access.USER").value(true))
                .andExpect(jsonPath("$[?(@.key=='ipo')].marketAccess.US.USER").value(true))
                .andExpect(jsonPath("$[?(@.key=='ipo')].marketAccess.INDIA.USER").value(false));
        mvc.perform(get("/api/v1/accounts/features").header("Authorization", someone))
                .andExpect(jsonPath("$[?(@.key=='crypto')].isEnabled").value(false))
                .andExpect(jsonPath("$[?(@.key=='ipo')].indiaEnabled").value(false));

        // A bad change in the list stops the whole list: the good one before it is not kept either.
        String bad = "{\"changes\":["
                + "{\"key\":\"sectors\",\"role\":\"USER\",\"isEnabled\":false},"
                + "{\"key\":\"crypto\",\"role\":\"USER\",\"indiaEnabled\":false}]}";
        mvc.perform(put("/api/v1/admin/features").header("Authorization", admin).contentType("application/json").content(bad))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/features").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.key=='sectors')].access.USER").value(true));

        mvc.perform(put("/api/v1/admin/features").header("Authorization", admin).contentType("application/json")
                .content("{\"changes\":[{\"key\":\"nope\",\"role\":\"USER\",\"isEnabled\":false}]}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/admin/features").header("Authorization", admin).contentType("application/json")
                .content("{\"changes\":[{\"key\":\"ipo\",\"role\":\"USER\"}]}")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/admin/features").header("Authorization", admin).contentType("application/json")
                .content("{\"changes\":[]}")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/admin/features").header("Authorization", admin).contentType("application/json")
                .content("{\"changes\":[{\"key\":\"ipo\",\"role\":\"BOSS\",\"isEnabled\":true}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/admin/features").header("Authorization", someone).contentType("application/json").content(batch))
                .andExpect(status().isForbidden());

        String restore = "{\"changes\":["
                + "{\"key\":\"crypto\",\"role\":\"USER\",\"isEnabled\":true},"
                + "{\"key\":\"ipo\",\"role\":\"USER\",\"indiaEnabled\":true}]}";
        mvc.perform(put("/api/v1/admin/features").header("Authorization", admin).contentType("application/json").content(restore))
                .andExpect(status().isOk());
    }

    private ResultActions listFor(String platform, String token) throws Exception {
        return mvc.perform(get("/api/v1/accounts/features").param("platform", platform).header("Authorization", token))
                .andExpect(status().isOk());
    }

    private ResultActions changeFor(String platform, String token, String change) throws Exception {
        return mvc.perform(put("/api/v1/admin/features").param("platform", platform).header("Authorization", token)
                .contentType("application/json").content("{\"changes\":[" + change + "]}"));
    }

    @Test
    void eachPhoneAppHasItsOwnSwitchesForUsersAndAnAdminSeesEverythingThere() throws Exception {
        String admin = admin();
        String someone = person();
        // iOS starts as the web app is; Android is off until there is an app.
        listFor("IOS", someone).andExpect(jsonPath("$.length()").value(SWITCHES))
                .andExpect(jsonPath("$[?(@.isEnabled==false)].key", org.hamcrest.Matchers.contains("compare-more")));
        listFor("ANDROID", someone)
                .andExpect(jsonPath("$[?(@.isEnabled==true)]", org.hamcrest.Matchers.hasSize(LINKS)))
                .andExpect(jsonPath("$[?(@.key=~/link-.*/ && @.isEnabled==false)]").isEmpty());
        listFor("ANDROID", admin).andExpect(jsonPath("$[?(@.isEnabled==false)]").isEmpty());

        try {
            changeFor("IOS", admin, "{\"key\":\"ipo\",\"role\":\"USER\",\"isEnabled\":false,\"usEnabled\":false}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.key=='ipo')].access.USER").value(false))
                    .andExpect(jsonPath("$[?(@.key=='ipo')].access.ADMIN").value(true))
                    .andExpect(jsonPath("$[?(@.key=='ipo')].marketAccess.US.USER").value(false));
            listFor("IOS", someone).andExpect(jsonPath("$[?(@.key=='ipo')].isEnabled").value(false))
                    .andExpect(jsonPath("$[?(@.key=='ipo')].usEnabled").value(false))
                    .andExpect(jsonPath("$[?(@.key=='ipo')].indiaEnabled").value(true));
            listFor("IOS", admin).andExpect(jsonPath("$[?(@.key=='ipo')].isEnabled").value(true));
            // The web app, also for a caller that names no app (the iOS app of today), keeps its own switch.
            listFor("WEB", someone).andExpect(jsonPath("$[?(@.key=='ipo')].isEnabled").value(true));
            mvc.perform(get("/api/v1/accounts/features").header("Authorization", someone))
                    .andExpect(jsonPath("$[?(@.key=='ipo')].isEnabled").value(true));
        } finally {
            changeFor("IOS", admin, "{\"key\":\"ipo\",\"role\":\"USER\",\"isEnabled\":true,\"usEnabled\":true}")
                    .andExpect(status().isOk());
        }
    }

    @Test
    void aPhoneAppHasWebsiteSwitchesForBothRolesApartFromTheWebApp() throws Exception {
        String admin = admin();
        String someone = person();
        String link = "$[?(@.key=='link-us-etf-finviz')]";
        try {
            changeFor("IOS", admin, "{\"key\":\"link-us-etf-finviz\",\"role\":\"ADMIN\",\"isEnabled\":false}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(link + ".access.ADMIN").value(false))
                    .andExpect(jsonPath(link + ".access.USER").value(true));
            listFor("IOS", admin).andExpect(jsonPath(link + ".isEnabled").value(false));
            listFor("IOS", someone).andExpect(jsonPath(link + ".isEnabled").value(true));
            for (String platform : new String[] {"WEB", "ANDROID"}) {
                listFor(platform, admin).andExpect(jsonPath(link + ".isEnabled").value(true));
            }

            changeFor("IOS", admin, "{\"key\":\"link-us-etf-finviz\",\"role\":\"ADMIN\",\"isEnabled\":true},"
                    + "{\"key\":\"link-us-etf-finviz\",\"role\":\"USER\",\"isEnabled\":false}").andExpect(status().isOk());
            listFor("IOS", admin).andExpect(jsonPath(link + ".isEnabled").value(true));
            listFor("IOS", someone).andExpect(jsonPath(link + ".isEnabled").value(false));
        } finally {
            changeFor("IOS", admin, "{\"key\":\"link-us-etf-finviz\",\"role\":\"ADMIN\",\"isEnabled\":true},"
                    + "{\"key\":\"link-us-etf-finviz\",\"role\":\"USER\",\"isEnabled\":true}").andExpect(status().isOk());
        }
    }

    @Test
    void anAdminPageCannotBeSwitchedOffInAPhoneAppAndABadAppIsRefused() throws Exception {
        String admin = admin();
        // The first change is fine, the second is not: neither is saved.
        changeFor("IOS", admin, "{\"key\":\"crypto\",\"role\":\"USER\",\"isEnabled\":false},"
                + "{\"key\":\"crypto\",\"role\":\"ADMIN\",\"isEnabled\":false}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.role").value("Admins see every page in the phone apps"));
        listFor("IOS", person()).andExpect(jsonPath("$[?(@.key=='crypto')].isEnabled").value(true));
        changeFor("WINDOWS", admin, "{\"key\":\"crypto\",\"role\":\"USER\",\"isEnabled\":false}")
                .andExpect(status().isBadRequest());
        changeFor("IOS", person(), "{\"key\":\"crypto\",\"role\":\"USER\",\"isEnabled\":false}")
                .andExpect(status().isForbidden());
    }
}
