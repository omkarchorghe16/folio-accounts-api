package com.foliopro.accounts.admin.system;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Queries against Prometheus (app.monitoring.prometheus-url). Values that are NaN (no data) are left out. */
@Component
public class PrometheusQueries {
    private final MonitoringProperties properties;
    private final ObjectMapper mapper;
    private final HttpClient client;

    public PrometheusQueries(MonitoringProperties properties, ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(properties.timeoutMillis())).build();
    }

    public boolean isConfigured() {
        return properties.prometheusUrl() != null && !properties.prometheusUrl().isBlank();
    }

    /** The value of each series, by the given label. */
    public Map<String, Double> byLabel(String promql, String label) throws IOException, InterruptedException {
        Map<String, Double> values = new HashMap<>();
        for (JsonNode series : results(promql)) {
            String key = series.path("metric").path(label).asString("");
            Double value = valueOf(series);
            if (!key.isEmpty() && value != null) {
                values.put(key, value);
            }
        }
        return values;
    }

    /** The value of a query that gives one number, or null when there is none. */
    public Double scalar(String promql) throws IOException, InterruptedException {
        for (JsonNode series : results(promql)) {
            Double value = valueOf(series);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    /** One series over time: its labels and the times at which it had a value. */
    public record Series(Map<String, String> labels, List<Instant> times) {
    }

    /** When each series had a value between two times, looked at every step. */
    public List<Series> range(String promql, Instant start, Instant end, Duration step) throws IOException, InterruptedException {
        List<Series> all = new ArrayList<>();
        for (JsonNode series : ask("/api/v1/query_range?query=" + URLEncoder.encode(promql, StandardCharsets.UTF_8) + "&start="
                + start.getEpochSecond() + "&end=" + end.getEpochSecond() + "&step=" + step.toSeconds())) {
            Map<String, String> labels = new HashMap<>();
            series.path("metric").properties().forEach(label -> labels.put(label.getKey(), label.getValue().asString("")));
            List<Instant> times = new ArrayList<>();
            series.path("values").forEach(value -> times.add(Instant.ofEpochSecond((long) value.path(0).asDouble(0))));
            all.add(new Series(labels, times));
        }
        return all;
    }

    private JsonNode results(String promql) throws IOException, InterruptedException {
        return ask("/api/v1/query?query=" + URLEncoder.encode(promql, StandardCharsets.UTF_8));
    }

    private JsonNode ask(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(properties.prometheusUrl() + path)).timeout(Duration.ofMillis(properties.timeoutMillis())).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("Prometheus answered " + response.statusCode());
        }
        return mapper.readTree(response.body()).path("data").path("result");
    }

    private static Double valueOf(JsonNode series) {
        double value = Double.parseDouble(series.path("value").path(1).asString("NaN"));
        return Double.isNaN(value) || Double.isInfinite(value) ? null : value;
    }
}
