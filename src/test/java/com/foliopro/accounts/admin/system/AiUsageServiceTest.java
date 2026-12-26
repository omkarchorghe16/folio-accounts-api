package com.foliopro.accounts.admin.system;

import tools.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AiUsageService against a small fake Prometheus that answers by the text of the query. */
class AiUsageServiceTest {
    private HttpServer prometheus;
    private final List<String> asked = new ArrayList<>();

    @BeforeEach
    void start() throws Exception {
        prometheus = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        prometheus.createContext("/api/v1/query", exchange -> {
            String query = URLDecoder.decode(exchange.getRequestURI().getRawQuery().substring("query=".length()), StandardCharsets.UTF_8);
            asked.add(query);
            byte[] body = answer(query).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        prometheus.start();
    }

    @AfterEach
    void stop() {
        prometheus.stop(0);
    }

    private static String series(String label, String name, String value) {
        return "{\"metric\":{\"" + label + "\":\"" + name + "\"},\"value\":[1,\"" + value + "\"]}";
    }

    private static String vector(String... series) {
        return "{\"status\":\"success\",\"data\":{\"resultType\":\"vector\",\"result\":[" + String.join(",", series) + "]}}";
    }

    private static String answer(String query) {
        boolean byProvider = query.contains("by (provider");
        boolean byType = query.contains("by (type");
        if (query.startsWith("histogram_quantile") && query.contains("0.95") && query.contains("folio_ai_wait_seconds_bucket")) {
            return vector(series("provider", "GEMINI", "4"));
        }
        if (query.startsWith("histogram_quantile")) {
            double q = query.contains("(0.5,") ? 0.5 : 0.95;
            if (byProvider) {
                return vector(series("provider", "GEMINI", String.valueOf(q * 40)), series("provider", "GROQ", String.valueOf(q * 10)));
            }
            if (byType) {
                return vector(series("type", "sector", "90"), series("type", "stock", "30"));
            }
            return vector("{\"metric\":{},\"value\":[1,\"" + q * 30 + "\"]}");
        }
        if (query.contains("folio_ai_fallback_total")) {
            return vector("{\"metric\":{},\"value\":[1,\"3\"]}");
        }
        if (query.contains("folio_ai_model_fallback_total")) {
            return vector();
        }
        if (query.contains("folio_ai_job_seconds_count")) {
            return query.contains("answered") ? vector(series("type", "sector", "9"), series("type", "stock", "20"))
                    : vector(series("type", "sector", "10"), series("type", "stock", "20"));
        }
        if (query.contains("folio_ai_request_seconds_count")) {
            if (byProvider) {
                String value = query.contains("rate_limited") ? "2" : query.contains("success") ? "16" : "20";
                return vector(series("provider", "GEMINI", value), series("provider", "GROQ", query.contains("success") ? "9" : "10"));
            }
            return vector("{\"metric\":{},\"value\":[1,\"" + (query.contains("success") ? "25" : "30") + "\"]}");
        }
        return vector();
    }

    private AiUsageService service(String url) {
        MonitoringProperties properties = new MonitoringProperties("http://x", "http://x", "http://x", url, 1000);
        return new AiUsageService(new PrometheusQueries(properties, JsonMapper.builderWithJackson2Defaults().build()), Clock.systemUTC());
    }

    @Test
    void readsTheNumbersPerProviderAndPerKindOfAnalysis() {
        AiUsageResponse usage = service("http://127.0.0.1:" + prometheus.getAddress().getPort()).usage(AiUsageService.Range.DAY);

        assertTrue(usage.prometheusAvailable());
        assertEquals("24h", usage.range());
        assertEquals(30.0, usage.totals().requests());
        assertEquals(25.0 / 30.0, usage.totals().successRatio(), 1e-9);
        assertEquals(15.0, usage.totals().medianSeconds());
        assertEquals(3.0, usage.totals().fallbacks());
        assertNull(usage.totals().modelFallbacks());
        assertEquals(List.of("GEMINI", "GROQ"), usage.providers().stream().map(AiUsageResponse.Provider::provider).toList());
        AiUsageResponse.Provider gemini = usage.providers().get(0);
        assertEquals(20.0, gemini.requests());
        assertEquals(0.8, gemini.successRatio(), 1e-9);
        assertEquals(2.0, gemini.rateLimited());
        assertEquals(20.0, gemini.medianSeconds());
        assertEquals(4.0, gemini.waitP95Seconds());
        assertNull(usage.providers().get(1).waitP95Seconds());
        assertEquals("stock", usage.kinds().get(0).type());
        assertEquals(0.9, usage.kinds().get(1).answeredRatio(), 1e-9);
        assertEquals(90.0, usage.kinds().get(1).p95Seconds());
    }

    @Test
    void theRangeBecomesThePrometheusWindowOnlyFromTheFixedList() {
        service("http://127.0.0.1:" + prometheus.getAddress().getPort()).usage(AiUsageService.Range.MONTH);

        assertTrue(asked.stream().anyMatch(query -> query.contains("[30d]")));
        assertEquals(AiUsageService.Range.WEEK, AiUsageService.Range.of("7d"));
        assertThrows(IllegalArgumentException.class, () -> AiUsageService.Range.of("1h] or vector(1) #"));
    }

    @Test
    void prometheusNotSetOrAwayGivesAnEmptyAnswerNotAnError() {
        AiUsageResponse notSet = service("").usage(AiUsageService.Range.DAY);
        AiUsageResponse away = service("http://127.0.0.1:1").usage(AiUsageService.Range.DAY);

        assertFalse(notSet.prometheusAvailable());
        assertFalse(away.prometheusAvailable());
        assertTrue(away.providers().isEmpty() && away.kinds().isEmpty());
        assertNull(away.totals().requests());
    }
}
