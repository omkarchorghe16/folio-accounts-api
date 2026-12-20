package com.foliopro.accounts.common.ratelimit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The real application refuses the third registration call of an address in a minute. The bodies are invalid, so no
 * account is created and no email is sent: the limit is counted before the controller looks at the body.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"ratelimit.enabled=true", "ratelimit.registration-per-address-per-minute=2"})
class RateLimitWiringTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void theApplicationAnswers429WithRetryAfterPastTheConfiguredLimit() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/v1/registration").contentType("application/json").content("{}"))
                    .andExpect(status().isBadRequest());
        }

        mvc.perform(post("/api/v1/registration").contentType("application/json").content("{}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("Too many requests.")));
        // Sign in has its own, higher limit.
        mvc.perform(post("/api/v1/auth/login").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
    }
}
