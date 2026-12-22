package com.foliopro.accounts.admin.system;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foliopro.accounts.admin.system.SystemStatusResponse.Metrics;
import com.foliopro.accounts.admin.system.SystemStatusResponse.ServiceStatus;
import com.foliopro.accounts.admin.system.SystemStatusResponse.Usage;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.LoginActivityRepository;
import com.foliopro.accounts.session.UserSessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Looks at the three services for the admin: each one's {@code /actuator/health} (UP or DOWN, and how long it took), their
 * last five minutes from Prometheus (traffic, errors, speed, memory, database pool) when it is set, and the accounts database
 * in numbers. A service that does not answer is DOWN; nothing here throws for a service that is away.
 */
@Service
public class SystemStatusService {
    private static final Logger log = LoggerFactory.getLogger(SystemStatusService.class);
    private static final String ACCOUNTS = "folio-accounts-api";
    private static final String PORTFOLIO = "folio-pro-api";
    private static final String MARKET_FEED = "folio-market-feed-svc";
    private static final String RATE = "rate(http_server_requests_seconds_count[5m])";

    private final MonitoringProperties properties;
    private final AccountRepository accounts;
    private final UserSessionRepository sessions;
    private final LoginActivityRepository activity;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final HttpClient client;

    public SystemStatusService(MonitoringProperties properties, AccountRepository accounts, UserSessionRepository sessions,
            LoginActivityRepository activity, ObjectMapper mapper, Clock clock) {
        this.properties = properties;
        this.accounts = accounts;
        this.sessions = sessions;
        this.activity = activity;
        this.mapper = mapper;
        this.clock = clock;
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(properties.timeoutMillis())).build();
    }

    @Transactional(readOnly = true)
    public SystemStatusResponse status() {
        CompletableFuture<ServiceStatus> accountsHealth = CompletableFuture.supplyAsync(
                () -> probe(ACCOUNTS, "Sign in, accounts and sessions", properties.accountsUrl()));
        CompletableFuture<ServiceStatus> portfolioHealth = CompletableFuture.supplyAsync(
                () -> probe(PORTFOLIO, "Portfolio, holdings and watchlists", properties.portfolioUrl()));
        CompletableFuture<ServiceStatus> marketHealth = CompletableFuture.supplyAsync(
                () -> probe(MARKET_FEED, "Market data, news and AI analyses", properties.marketFeedUrl()));
        Map<String, Metrics> metrics = metricsByJob();
        List<ServiceStatus> services = List.of(accountsHealth.join(), portfolioHealth.join(), marketHealth.join()).stream()
                .map(service -> new ServiceStatus(service.service(), service.purpose(), service.status(),
                        service.responseMillis(), metrics.get(service.service())))
                .toList();
        return new SystemStatusResponse(clock.instant(), services, !metrics.isEmpty(), usage());
    }

    private Usage usage() {
        Instant now = clock.instant();
        Instant dayAgo = now.minus(Duration.ofHours(24));
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (Object[] row : accounts.countByStatus()) {
            byStatus.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        return new Usage(byStatus, sessions.countByEndedAtIsNullAndExpiresAtAfter(now),
                activity.countByEventAndOccurredAtAfter(ActivityEvent.LOGIN_SUCCESS, dayAgo),
                activity.countByEventAndOccurredAtAfter(ActivityEvent.LOGIN_FAILED, dayAgo),
                activity.countByEventAndOccurredAtAfter(ActivityEvent.LOGIN_BLOCKED, dayAgo),
                accounts.countByCreatedAtAfter(dayAgo));
    }

    private ServiceStatus probe(String service, String purpose, String baseUrl) {
        long started = System.nanoTime();
        String status = "DOWN";
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/actuator/health"))
                    .timeout(Duration.ofMillis(properties.timeoutMillis())).GET().build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode body = mapper.readTree(response.body());
            status = response.statusCode() == 200 && "UP".equals(body.path("status").asText()) ? "UP" : "DOWN";
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception) {
            log.warn("Health check of {} failed: {}", service, exception.getClass().getSimpleName());
        }
        return new ServiceStatus(service, purpose, status, (System.nanoTime() - started) / 1_000_000, null);
    }

    /** The last five minutes of each service; empty when Prometheus is not set or does not answer. */
    private Map<String, Metrics> metricsByJob() {
        if (properties.prometheusUrl() == null || properties.prometheusUrl().isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Double> requests = query("sum by (job)(" + RATE + ")");
            Map<String, Double> errors = query("sum by (job)(rate(http_server_requests_seconds_count{status=~\"5..\"}[5m]))");
            Map<String, Double> p95 = query("histogram_quantile(0.95, sum by (job, le)(rate(http_server_requests_seconds_bucket[5m])))");
            Map<String, Double> heap = query("sum by (job)(jvm_memory_used_bytes{area=\"heap\"})");
            Map<String, Double> heapMax = query("sum by (job)(jvm_memory_max_bytes{area=\"heap\"})");
            Map<String, Double> poolActive = query("sum by (job)(hikaricp_connections_active)");
            Map<String, Double> poolMax = query("sum by (job)(hikaricp_connections_max)");
            Map<String, Double> uptime = query("max by (job)(process_uptime_seconds)");
            Map<String, Metrics> result = new HashMap<>();
            for (String job : List.of(ACCOUNTS, PORTFOLIO, MARKET_FEED)) {
                Double rate = requests.get(job);
                Double errorRate = errors.get(job);
                Double ratio = rate == null || rate == 0 ? Double.valueOf(0) : (errorRate == null ? 0 : errorRate) / rate;
                result.put(job, new Metrics(rate, rate == null ? null : ratio, millis(p95.get(job)), megabytes(heap.get(job)),
                        megabytes(heapMax.get(job)), poolActive.get(job), poolMax.get(job), uptime.get(job)));
            }
            return result;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return Map.of();
        } catch (Exception exception) {
            log.warn("Prometheus did not answer: {}", exception.getClass().getSimpleName());
            return Map.of();
        }
    }

    private static Double millis(Double seconds) {
        return seconds == null || seconds.isNaN() ? null : seconds * 1000;
    }

    private static Double megabytes(Double bytes) {
        return bytes == null || bytes < 0 ? null : bytes / (1024 * 1024);
    }

    /** One instant query; the value of each series by its {@code job} label (NaN left out). */
    private Map<String, Double> query(String promql) throws Exception {
        String url = properties.prometheusUrl() + "/api/v1/query?query=" + URLEncoder.encode(promql, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(properties.timeoutMillis())).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Prometheus answered " + response.statusCode());
        }
        Map<String, Double> values = new HashMap<>();
        for (JsonNode series : mapper.readTree(response.body()).path("data").path("result")) {
            String job = series.path("metric").path("job").asText("");
            double value = Double.parseDouble(series.path("value").path(1).asText("NaN"));
            if (!job.isEmpty() && !Double.isNaN(value)) {
                values.put(job, value);
            }
        }
        return values;
    }
}
