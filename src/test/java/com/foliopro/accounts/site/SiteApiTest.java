package com.foliopro.accounts.site;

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
class SiteApiTest {

    @Autowired
    private MockMvc mvc;

    private static final String BODY = """
            {"legalName":" Folio Pro Pvt Ltd ","registration":"","phone":"+91 98765 43210","email":"hello@example.com",
             "address":"1 Main Road","website":"https://example.com","androidUrl":"https://play.google.com/store/apps/details?id=x","iosUrl":""}
            """;

    @Test
    void everyoneReadsTheDetailsWithoutAToken() throws Exception {
        mvc.perform(get("/api/v1/site"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").exists())
                .andExpect(jsonPath("$.androidUrl").exists());
    }

    @Test
    void onlyTheAdminSavesAndEmptyValuesClear() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        String user = "Bearer " + TestAccounts.login(mvc, email).get("accessToken").asText();
        mvc.perform(put("/api/v1/admin/site").header("Authorization", user)
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/admin/site").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());

        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        mvc.perform(put("/api/v1/admin/site").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.legalName").value("Folio Pro Pvt Ltd"))
                .andExpect(jsonPath("$.iosUrl").value(""));
        mvc.perform(get("/api/v1/site"))
                .andExpect(jsonPath("$.phone").value("+91 98765 43210"))
                .andExpect(jsonPath("$.androidUrl").value("https://play.google.com/store/apps/details?id=x"));

        mvc.perform(put("/api/v1/admin/site").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.phone").value(""));
    }

    @Test
    void rejectsABadEmailPhoneOrLink() throws Exception {
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        for (String bad : new String[] {"{\"email\":\"nope\"}", "{\"phone\":\"call me\"}", "{\"androidUrl\":\"javascript:alert(1)\"}"}) {
            mvc.perform(put("/api/v1/admin/site").header("Authorization", admin)
                    .contentType(MediaType.APPLICATION_JSON).content(bad)).andExpect(status().isBadRequest());
        }
    }
}
