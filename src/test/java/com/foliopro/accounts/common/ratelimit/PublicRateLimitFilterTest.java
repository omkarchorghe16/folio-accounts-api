package com.foliopro.accounts.common.ratelimit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.ServletException;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class PublicRateLimitFilterTest {
    // Built as Spring Boot builds its own: with the date module and the ProblemDetail mixin the filter relies on.
    private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults()
            .addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class).build();
    private SimpleMeterRegistry meters;
    private PublicRateLimitFilter filter;

    @BeforeEach
    void setUp() {
        meters = new SimpleMeterRegistry();
        filter = new PublicRateLimitFilter(new RateLimitProperties(true, 3, 2, 1), mapper, meters);
    }

    private MockHttpServletResponse call(String method, String path, String forwardedFor)
            throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr("10.0.0.1");
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void thePastTheLimitCallGetsAProblemWithRetryAfterAndAnotherAddressIsNotAffected() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertEquals(200, call("POST", "/api/v1/auth/login", "203.0.113.5").getStatus());
        }
        MockHttpServletResponse refused = call("POST", "/api/v1/auth/login", "203.0.113.5");

        assertEquals(429, refused.getStatus());
        assertTrue(Long.parseLong(refused.getHeader("Retry-After")) >= 1);
        assertTrue(refused.getContentType().startsWith("application/problem+json"));
        JsonNode body = mapper.readTree(refused.getContentAsString());
        assertEquals(429, body.get("status").asInt(0));
        assertTrue(body.get("detail").asString("").startsWith("Too many requests. Try again in "));
        assertEquals(body.get("detail").asString(""), body.get("message").asString(""));
        assertTrue(body.get("details").isObject());
        assertEquals("/api/v1/auth/login", body.get("instance").asString(""));
        assertEquals(200, call("POST", "/api/v1/auth/login", "203.0.113.6").getStatus());
        assertEquals(1.0, meters.get("ratelimit.requests").tag("group", "login").tag("result", "rejected").counter().count());
    }

    @Test
    void signInAdminSignInAndRefreshShareOneLimitPerAddress() throws Exception {
        assertEquals(200, call("POST", "/api/v1/auth/login", "203.0.113.5").getStatus());
        assertEquals(200, call("POST", "/api/v1/auth/admin/login", "203.0.113.5").getStatus());
        assertEquals(200, call("POST", "/api/v1/auth/refresh", "203.0.113.5").getStatus());

        assertEquals(429, call("POST", "/api/v1/auth/login", "203.0.113.5").getStatus());
    }

    @Test
    void registrationAndRecoveryHaveTheirOwnLowerLimits() throws Exception {
        assertEquals(200, call("POST", "/api/v1/registration", "203.0.113.5").getStatus());
        assertEquals(200, call("POST", "/api/v1/registration", "203.0.113.5").getStatus());
        assertEquals(429, call("POST", "/api/v1/registration", "203.0.113.5").getStatus());

        assertEquals(200, call("POST", "/api/v1/auth/forgot-password", "203.0.113.5").getStatus());
        assertEquals(429, call("POST", "/api/v1/auth/reset-password", "203.0.113.5").getStatus());
        assertEquals(429, call("POST", "/api/v1/auth/reset-with-code", "203.0.113.5").getStatus());
        // The sign in limit of the same address was not used up by them.
        assertEquals(200, call("POST", "/api/v1/auth/login", "203.0.113.5").getStatus());
    }

    @Test
    void onlyTheLastForwardedAddressCountsSoWritingAnotherOneDoesNotHelp() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertEquals(200, call("POST", "/api/v1/auth/login", "1.1.1." + i + ", 203.0.113.5").getStatus());
        }

        assertEquals(429, call("POST", "/api/v1/auth/login", "9.9.9.9, 203.0.113.5").getStatus());
    }

    @Test
    void everythingElseIsNeverLimited() throws Exception {
        for (int i = 0; i < 20; i++) {
            assertEquals(200, call("GET", "/api/v1/auth/login", "203.0.113.5").getStatus());
            assertEquals(200, call("POST", "/api/v1/accounts/me/password", "203.0.113.5").getStatus());
            assertEquals(200, call("GET", "/api/v1/registration/options", "203.0.113.5").getStatus());
            assertEquals(200, call("POST", "/api/v1/auth/logout", "203.0.113.5").getStatus());
        }
    }

    @Test
    void aLimitOfZeroAndTheMasterSwitchTurnTheLimitOff() throws Exception {
        filter = new PublicRateLimitFilter(new RateLimitProperties(true, 0, 2, 1), mapper, meters);
        for (int i = 0; i < 30; i++) {
            assertEquals(200, call("POST", "/api/v1/auth/login", "203.0.113.5").getStatus());
        }
        filter = new PublicRateLimitFilter(new RateLimitProperties(false, 1, 1, 1), mapper, meters);
        for (int i = 0; i < 5; i++) {
            assertEquals(200, call("POST", "/api/v1/registration", "203.0.113.5").getStatus());
        }
    }
}
