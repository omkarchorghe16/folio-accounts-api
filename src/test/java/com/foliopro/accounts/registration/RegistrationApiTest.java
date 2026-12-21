package com.foliopro.accounts.registration;

import com.foliopro.accounts.TestAccounts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RegistrationApiTest {

    @Autowired
    private MockMvc mvc;

    private String registerWith(String json) throws Exception {
        return mvc.perform(post("/api/v1/registration").contentType("application/json").content(json))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void optionsListProfessionsCountriesWithStatesAndSectorsWithIndustries() throws Exception {
        mvc.perform(get("/api/v1/registration/options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.professions.length()", greaterThan(10)))
                .andExpect(jsonPath("$.countries[?(@.code=='US')].states.length()").value(51))
                .andExpect(jsonPath("$.countries[?(@.code=='IN')].states.length()").value(36))
                .andExpect(jsonPath("$.countries[?(@.code=='GB')].states.length()").value(0))
                .andExpect(jsonPath("$.countries[?(@.code=='US')].currencyCode").value("USD"))
                .andExpect(jsonPath("$.sectors[0].industries.length()", greaterThan(2)));
    }

    @Test
    void registersAnAccountAndReturnsItWithoutThePassword() throws Exception {
        long industryId = TestAccounts.firstIndustryId(mvc);
        String email = TestAccounts.newEmail().toUpperCase();

        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(TestAccounts.registrationJson(email, industryId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.firstName").value("Asha"))
                .andExpect(jsonPath("$.countryName").value("United States"))
                .andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.stateName").value("California"))
                .andExpect(jsonPath("$.age").isNumber())
                .andExpect(jsonPath("$.recoveryCode").value(matchesPattern("[A-Z2-9]{4}(-[A-Z2-9]{4}){3}")))
                .andExpect(jsonPath("$.hasRecoveryCode").value(true))
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andExpect(jsonPath("$.annualIncome").value(120000.50))
                .andExpect(jsonPath("$.riskTolerance").value(60))
                .andExpect(jsonPath("$.investmentFocus", hasSize(1)))
                .andExpect(jsonPath("$.investmentFocus[0].industryId").value(industryId))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("\"password\""))))
                .andExpect(content().string(not(containsString(TestAccounts.PASSWORD))));
    }

    @Test
    void optionalFieldsCanBeLeftOut() throws Exception {
        long industryId = TestAccounts.firstIndustryId(mvc);
        String json = """
                {"firstName":"Li","lastName":"Wei","email":"%s","password":"Sunrise2026","dateOfBirth":"1985-01-02",
                 "countryCode":"GB","industryIds":[%d]}""".formatted(TestAccounts.newEmail(), industryId);

        mvc.perform(post("/api/v1/registration").contentType("application/json").content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.riskTolerance").doesNotExist())
                .andExpect(jsonPath("$.profession").doesNotExist())
                .andExpect(jsonPath("$.stateCode").doesNotExist());
    }

    @Test
    void aSecondRegistrationWithTheSameEmailIsRefusedWith409EvenInAnotherCase() throws Exception {
        long industryId = TestAccounts.firstIndustryId(mvc);
        String email = TestAccounts.newEmail();
        mvc.perform(post("/api/v1/registration").contentType("application/json")
                .content(TestAccounts.registrationJson(email, industryId))).andExpect(status().isCreated());

        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(TestAccounts.registrationJson(email.toUpperCase(), industryId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.details.email").exists());
    }

    @Test
    void missingRequiredFieldsAreAllReportedTogether() throws Exception {
        mvc.perform(post("/api/v1/registration").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.firstName").exists())
                .andExpect(jsonPath("$.details.lastName").exists())
                .andExpect(jsonPath("$.details.email").exists())
                .andExpect(jsonPath("$.details.password").exists())
                .andExpect(jsonPath("$.details.countryCode").exists())
                .andExpect(jsonPath("$.details.dateOfBirth").doesNotExist())
                .andExpect(jsonPath("$.details.industryIds").doesNotExist());
    }

    @Test
    void onlyNamesEmailPasswordAndCountryAreNeeded() throws Exception {
        String json = """
                {"firstName":"Li","lastName":"Wei","email":"%s","password":"Sunrise2026","countryCode":"GB"}"""
                .formatted(TestAccounts.newEmail());

        mvc.perform(post("/api/v1/registration").contentType("application/json").content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dateOfBirth").doesNotExist())
                .andExpect(jsonPath("$.age").doesNotExist())
                .andExpect(jsonPath("$.investmentFocus", hasSize(0)))
                .andExpect(jsonPath("$.recoveryCode").isString());
    }

    @Test
    void aCommonPasswordOrOneWithTheNameInItIsRefused() throws Exception {
        long industryId = TestAccounts.firstIndustryId(mvc);
        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(TestAccounts.registrationJson(TestAccounts.newEmail(), industryId).replace("Sunrise2026", "Password123")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.password").value(containsString("too common")));
        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(TestAccounts.registrationJson(TestAccounts.newEmail(), industryId).replace("Sunrise2026", "MyAsha2026")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.password").value(containsString("name or email")));
    }

    @Test
    void aFilledHiddenFieldMeansARobotAndIsRefused() throws Exception {
        String json = TestAccounts.registrationJson(TestAccounts.newEmail(), TestAccounts.firstIndustryId(mvc))
                .replace("{\"firstName\"", "{\"website\":\"http://spam.example\",\"firstName\"");
        mvc.perform(post("/api/v1/registration").contentType("application/json").content(json))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.website").exists());
    }

    @Test
    void theAdminCanCloseAndReopenRegistration() throws Exception {
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        long industryId = TestAccounts.firstIndustryId(mvc);
        mvc.perform(put("/api/v1/admin/site").header("Authorization", admin).contentType("application/json")
                .content("{\"registrationOpen\":false}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.registrationOpen").value(false));
        try {
            mvc.perform(get("/api/v1/site")).andExpect(jsonPath("$.registrationOpen").value(false));
            mvc.perform(post("/api/v1/registration").contentType("application/json")
                            .content(TestAccounts.registrationJson(TestAccounts.newEmail(), industryId)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value(containsString("closed")));
        } finally {
            mvc.perform(put("/api/v1/admin/site").header("Authorization", admin).contentType("application/json")
                    .content("{\"registrationOpen\":true}")).andExpect(status().isOk());
        }
        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(TestAccounts.registrationJson(TestAccounts.newEmail(), industryId)))
                .andExpect(status().isCreated());
    }

    @Test
    void weakPasswordBadEmailAndOutOfRangeRiskAreRefused() throws Exception {
        long industryId = TestAccounts.firstIndustryId(mvc);
        String json = TestAccounts.registrationJson("not-an-email", industryId)
                .replace("Sunrise2026", "allletters").replace("\"riskTolerance\":60", "\"riskTolerance\":101");

        mvc.perform(post("/api/v1/registration").contentType("application/json").content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.email").exists())
                .andExpect(jsonPath("$.details.password").value("Use at least one letter and one digit"))
                .andExpect(jsonPath("$.details.riskTolerance").exists());
    }

    @Test
    void aPasswordOverSeventyTwoBytesIsRefused() throws Exception {
        long industryId = TestAccounts.firstIndustryId(mvc);
        String longPassword = "é1" + "é".repeat(35);
        String json = TestAccounts.registrationJson(TestAccounts.newEmail(), industryId)
                .replace("Sunrise2026", longPassword);

        mvc.perform(post("/api/v1/registration").contentType("application/json").content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.password").exists());
    }

    @Test
    void someoneUnder18OrBornInTheFutureIsRefused() throws Exception {
        long industryId = TestAccounts.firstIndustryId(mvc);
        String young = java.time.LocalDate.now().minusYears(17).toString();
        String underage = TestAccounts.registrationJson(TestAccounts.newEmail(), industryId)
                .replace("1990-05-17", young);
        String future = TestAccounts.registrationJson(TestAccounts.newEmail(), industryId)
                .replace("1990-05-17", java.time.LocalDate.now().plusDays(1).toString());

        mvc.perform(post("/api/v1/registration").contentType("application/json").content(underage))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.dateOfBirth").value("You must be at least 18 years old"));
        mvc.perform(post("/api/v1/registration").contentType("application/json").content(future))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.dateOfBirth").exists());
    }

    @Test
    void stateRulesFollowTheCountry() throws Exception {
        long industryId = TestAccounts.firstIndustryId(mvc);
        String base = TestAccounts.registrationJson(TestAccounts.newEmail(), industryId);

        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(base.replace("\"stateCode\":\"CA\",", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.stateCode").value("State is required for this country"));
        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(base.replace("\"stateCode\":\"CA\"", "\"stateCode\":\"ZZ\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.stateCode").value("Not a known state of this country"));
        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(base.replace("\"countryCode\":\"US\"", "\"countryCode\":\"GB\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.stateCode").exists());
        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(base.replace("\"countryCode\":\"US\"", "\"countryCode\":\"XX\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.countryCode").value("Not a known country"));
    }

    @Test
    void unknownProfessionUnknownIndustryAndPastRetirementYearAreRefused() throws Exception {
        long industryId = TestAccounts.firstIndustryId(mvc);
        String json = TestAccounts.registrationJson(TestAccounts.newEmail(), industryId)
                .replace("\"industryIds\":[" + industryId + "]", "\"professionId\":999999,\"industryIds\":[999999]")
                .replace("2055", "2001");

        mvc.perform(post("/api/v1/registration").contentType("application/json").content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.professionId").exists())
                .andExpect(jsonPath("$.details.industryIds").exists())
                .andExpect(jsonPath("$.details.retirementTargetYear").exists());
    }

    @Test
    void aProfessionAndSeveralIndustriesAreSaved() throws Exception {
        String options = mvc.perform(get("/api/v1/registration/options")).andReturn().getResponse()
                .getContentAsString();
        com.fasterxml.jackson.databind.JsonNode tree = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(options);
        long professionId = tree.get("professions").get(0).get("id").asLong();
        long first = tree.get("sectors").get(0).get("industries").get(0).get("id").asLong();
        long second = tree.get("sectors").get(1).get("industries").get(0).get("id").asLong();
        String json = TestAccounts.registrationJson(TestAccounts.newEmail(), first)
                .replace("\"industryIds\":[" + first + "]",
                        "\"professionId\":" + professionId + ",\"industryIds\":[" + first + "," + second + ","
                                + first + "]");

        mvc.perform(post("/api/v1/registration").contentType("application/json").content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.profession.id").value(professionId))
                .andExpect(jsonPath("$.investmentFocus", hasSize(2)));
    }

    @Test
    void malformedJsonIsAPlain400() throws Exception {
        mvc.perform(post("/api/v1/registration").contentType("application/json").content("{\"firstName\":"))
                .andExpect(status().isBadRequest());
        org.junit.jupiter.api.Assertions.assertNotNull(registerWith("{}"));
    }
}
