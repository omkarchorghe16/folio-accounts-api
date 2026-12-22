package com.foliopro.accounts.preferences;

import com.foliopro.accounts.TestAccounts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PreferencesApiTest {
    private static final String PATH = "/api/v1/accounts/me/preferences";

    @Autowired
    private MockMvc mvc;

    private String person() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        return "Bearer " + TestAccounts.login(mvc, email).get("accessToken").asText();
    }

    private static String body(String startPage, String market, boolean hide) {
        return body(startPage, market, hide, "DMY", "AUTO", false, "GEMINI");
    }

    private static String body(String startPage, String market, boolean hide, String date, String number,
                               boolean compact, String ai) {
        return "{\"startPage\":" + (startPage == null ? "null" : "\"" + startPage + "\"")
                + ",\"defaultMarket\":\"" + market + "\",\"hideAmounts\":" + hide
                + ",\"dateFormat\":\"" + date + "\",\"numberFormat\":\"" + number
                + "\",\"compactTables\":" + compact + ",\"aiProvider\":\"" + ai + "\"}";
    }

    @Test
    void needsATokenAndStartsWithDefaults() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH).header("Authorization", person()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startPage").doesNotExist())
                .andExpect(jsonPath("$.defaultMarket").value("US"))
                .andExpect(jsonPath("$.hideAmounts").value(false))
                .andExpect(jsonPath("$.dateFormat").value("DMY"))
                .andExpect(jsonPath("$.numberFormat").value("AUTO"))
                .andExpect(jsonPath("$.compactTables").value(false))
                .andExpect(jsonPath("$.aiProvider").value("GEMINI"))
                .andExpect(jsonPath("$.theme").value("DARK"));
    }

    @Test
    void savesPerAccountAndClearsTheStartPage() throws Exception {
        String one = person();
        String two = person();
        mvc.perform(put(PATH).header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                        .content(body("sectors", "INDIA", true)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.startPage").value("sectors"));
        mvc.perform(get(PATH).header("Authorization", one))
                .andExpect(jsonPath("$.defaultMarket").value("INDIA")).andExpect(jsonPath("$.hideAmounts").value(true));
        mvc.perform(get(PATH).header("Authorization", two)).andExpect(jsonPath("$.defaultMarket").value("US"));
        mvc.perform(put(PATH).header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                        .content(body("", "US", false)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.startPage").doesNotExist());
    }

    @Test
    void savesDisplayChoicesAndRejectsUnknownOnes() throws Exception {
        String token = person();
        mvc.perform(put(PATH).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body(null, "US", false, "ISO", "INDIAN", true, "GROQ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateFormat").value("ISO"))
                .andExpect(jsonPath("$.numberFormat").value("INDIAN"))
                .andExpect(jsonPath("$.compactTables").value(true))
                .andExpect(jsonPath("$.aiProvider").value("GROQ"));
        mvc.perform(put(PATH).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body(null, "US", false, "ISO", "INDIAN", true, "CLAUDE")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.aiProvider").value("CLAUDE"));
        for (String bad : new String[] {body(null, "US", false, "XX", "AUTO", false, "GEMINI"),
                body(null, "US", false, "DMY", "ODD", false, "GEMINI"), body(null, "US", false, "DMY", "AUTO", false, "GPT")}) {
            mvc.perform(put(PATH).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(bad))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void savesTheThemeAndKeepsItWhenAnOlderAppLeavesItOut() throws Exception {
        String token = person();
        String withTheme = body(null, "US", false).replace("}", ",\"theme\":\"LIGHT\"}");
        mvc.perform(put(PATH).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(withTheme))
                .andExpect(status().isOk()).andExpect(jsonPath("$.theme").value("LIGHT"));
        // The web app before themes sends no theme: the choice stays.
        mvc.perform(put(PATH).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body(null, "INDIA", true)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.theme").value("LIGHT"))
                .andExpect(jsonPath("$.defaultMarket").value("INDIA"));
        mvc.perform(put(PATH).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body(null, "US", false).replace("}", ",\"theme\":\"NEON\"}")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsAnUnknownPageOrMarket() throws Exception {
        String token = person();
        mvc.perform(put(PATH).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body("nowhere", "US", false)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.startPage").exists());
        mvc.perform(put(PATH).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body("sectors", "MARS", false)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.defaultMarket").exists());
    }
}
