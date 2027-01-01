package com.foliopro.accounts.common.ratelimit;

import tools.jackson.databind.ObjectMapper;
import com.foliopro.accounts.common.config.RequestPaths;
import com.foliopro.accounts.common.exception.Problems;
import io.github.bucket4j.ConsumptionProbe;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Map;

/**
 * Limits, per client address, the POST endpoints anyone can call: sign in, registration and account recovery. They are what
 * password guessing, fake sign ups and email flooding use. Answers 429 with {@code Retry-After} and the standard problem
 * body past a limit. The per-email lock of sign in stays: it holds whatever address a guesser uses. Runs just after
 * {@code RequestLoggingFilter}, so a refusal has a request ID and is logged with its status.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class PublicRateLimitFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(PublicRateLimitFilter.class);

    private static final String LOGIN = "login";
    private static final String REGISTRATION = "registration";
    private static final String RECOVERY = "recovery";
    /** Path to the group whose limit counts it. */
    private static final Map<String, String> GROUP_OF_PATH = Map.of(
            "/api/v1/auth/login", LOGIN,
            "/api/v1/auth/admin/login", LOGIN,
            "/api/v1/auth/refresh", LOGIN,
            "/api/v1/registration", REGISTRATION,
            "/api/v1/auth/forgot-password", RECOVERY,
            "/api/v1/auth/reset-password", RECOVERY,
            "/api/v1/auth/reset-with-code", RECOVERY,
            "/api/v1/auth/confirm-email", RECOVERY);

    private final RateLimitProperties properties;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meters;
    private final RateBuckets buckets = new RateBuckets();

    public PublicRateLimitFilter(RateLimitProperties properties, ObjectMapper objectMapper, MeterRegistry meters) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.meters = meters;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !properties.enabled() || !"POST".equals(request.getMethod()) || groupOf(request) == null;
    }

    private static String groupOf(HttpServletRequest request) {
        String path = RequestPaths.of(request);
        String trimmed = path.endsWith("/") && path.length() > 1 ? path.substring(0, path.length() - 1) : path;
        return GROUP_OF_PATH.get(trimmed);
    }

    private int limitOf(String group) {
        return switch (group) {
            case LOGIN -> properties.loginPerAddressPerMinute();
            case REGISTRATION -> properties.registrationPerAddressPerMinute();
            default -> properties.recoveryPerAddressPerMinute();
        };
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String group = groupOf(request);
        int perMinute = limitOf(group);
        if (perMinute > 0) {
            ConsumptionProbe probe = buckets.tryConsume(group + ":" + ClientAddress.of(request), perMinute);
            meters.counter("ratelimit.requests", "group", group, "scope", "address",
                    "result", probe.isConsumed() ? "allowed" : "rejected").increment();
            if (!probe.isConsumed()) {
                refuse(request, response, group, perMinute, probe);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void refuse(HttpServletRequest request, HttpServletResponse response, String group, int perMinute,
                        ConsumptionProbe probe) throws IOException {
        long seconds = Math.max(1, Duration.ofNanos(probe.getNanosToWaitForRefill()).plusMillis(999).toSeconds());
        // The address is not logged: it is personal data, and the metric already counts the rejection.
        log.warn("Refused a call over the address limit: group={} perMinute={} retryAfterSeconds={}", group, perMinute,
                seconds);
        ProblemDetail problem = Problems.of(HttpStatus.TOO_MANY_REQUESTS,
                "Too many requests. Try again in " + seconds + (seconds == 1 ? " second." : " seconds."), Map.of());
        problem.setInstance(URI.create(request.getRequestURI()));
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(seconds));
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
