package com.foliopro.accounts.admin.system;

import com.foliopro.accounts.admin.system.AiUsageResponse.Kind;
import com.foliopro.accounts.admin.system.AiUsageResponse.Provider;
import com.foliopro.accounts.admin.system.AiUsageResponse.Totals;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The AI numbers on Admin > Metrics (folio_ai_* metrics that folio-market-feed-svc records), read from Prometheus. The range is
 * one of a fixed few, so nothing the caller sends reaches a query. Nothing throws when Prometheus is away: the answer says so.
 */
@Service
public class AiUsageService {
    private static final Logger log = LoggerFactory.getLogger(AiUsageService.class);

    /** The time ranges the page offers; the value goes into a PromQL window. */
    public enum Range {
        HOUR("1h"), SIX_HOURS("6h"), DAY("24h"), WEEK("7d"), MONTH("30d");

        private final String window;

        Range(String window) {
            this.window = window;
        }

        public String window() {
            return window;
        }

        public static Range of(String text) {
            for (Range range : values()) {
                if (range.window.equals(text)) {
                    return range;
                }
            }
            throw new IllegalArgumentException("range must be one of 1h, 6h, 24h, 7d, 30d");
        }
    }

    private final PrometheusQueries prometheus;
    private final Clock clock;

    public AiUsageService(PrometheusQueries prometheus, Clock clock) {
        this.prometheus = prometheus;
        this.clock = clock;
    }

    public AiUsageResponse usage(Range range) {
        if (!prometheus.isConfigured()) {
            return unavailable(range);
        }
        String w = range.window();
        String requestCount = "folio_ai_request_seconds_count";
        String ok = "outcome=\"success\"";
        try {
            Map<String, Double> requests = prometheus.byLabel("sum by (provider)(increase(" + requestCount + "[" + w + "]))", "provider");
            Map<String, Double> answered = prometheus.byLabel(
                    "sum by (provider)(increase(" + requestCount + "{" + ok + "}[" + w + "]))", "provider");
            Map<String, Double> limited = prometheus.byLabel(
                    "sum by (provider)(increase(" + requestCount + "{outcome=\"rate_limited\"}[" + w + "]))", "provider");
            Map<String, Double> median = prometheus.byLabel(quantile(0.5, "folio_ai_request_seconds_bucket{" + ok + "}", "provider", w), "provider");
            Map<String, Double> p95 = prometheus.byLabel(quantile(0.95, "folio_ai_request_seconds_bucket{" + ok + "}", "provider", w), "provider");
            Map<String, Double> wait = prometheus.byLabel(quantile(0.95, "folio_ai_wait_seconds_bucket", "provider", w), "provider");

            Map<String, Double> jobs = prometheus.byLabel("sum by (type)(increase(folio_ai_job_seconds_count[" + w + "]))", "type");
            Map<String, Double> jobsAnswered = prometheus.byLabel(
                    "sum by (type)(increase(folio_ai_job_seconds_count{outcome=\"answered\"}[" + w + "]))", "type");
            Map<String, Double> jobP95 = prometheus.byLabel(quantile(0.95, "folio_ai_job_seconds_bucket", "type", w), "type");

            Double total = prometheus.scalar("sum(increase(" + requestCount + "[" + w + "]))");
            Double totalOk = prometheus.scalar("sum(increase(" + requestCount + "{" + ok + "}[" + w + "]))");
            Totals totals = new Totals(total, ratio(totalOk, total),
                    prometheus.scalar(quantile(0.5, "folio_ai_request_seconds_bucket{" + ok + "}", null, w)),
                    prometheus.scalar(quantile(0.95, "folio_ai_request_seconds_bucket{" + ok + "}", null, w)),
                    prometheus.scalar("sum(increase(folio_ai_fallback_total[" + w + "]))"),
                    prometheus.scalar("sum(increase(folio_ai_model_fallback_total[" + w + "]))"));

            List<Provider> providers = new ArrayList<>();
            for (String name : sorted(requests.keySet(), wait.keySet())) {
                providers.add(new Provider(name, requests.get(name), ratio(answered.get(name), requests.get(name)),
                        limited.get(name), median.get(name), p95.get(name), wait.get(name)));
            }
            providers.sort(Comparator.comparing(Provider::provider));
            List<Kind> kinds = new ArrayList<>();
            for (String type : sorted(jobs.keySet(), jobP95.keySet())) {
                kinds.add(new Kind(type, jobs.get(type), ratio(jobsAnswered.get(type), jobs.get(type)), jobP95.get(type)));
            }
            kinds.sort(Comparator.comparingDouble((Kind kind) -> kind.analyses() == null ? 0.0 : kind.analyses().doubleValue()).reversed());
            return new AiUsageResponse(clock.instant(), w, true, totals, providers, kinds);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return unavailable(range);
        } catch (Exception exception) {
            log.warn("Prometheus did not answer for the AI numbers: {}", exception.getClass().getSimpleName());
            return unavailable(range);
        }
    }

    private AiUsageResponse unavailable(Range range) {
        return new AiUsageResponse(clock.instant(), range.window(), false, new Totals(null, null, null, null, null, null),
                List.of(), List.of());
    }

    private static String quantile(double q, String bucketSelector, String by, String window) {
        String grouping = by == null ? "le" : by + ", le";
        return "histogram_quantile(" + q + ", sum by (" + grouping + ")(increase(" + bucketSelector + "[" + window + "])))";
    }

    private static Double ratio(Double part, Double whole) {
        return part == null || whole == null || whole == 0 ? null : part / whole;
    }

    @SafeVarargs
    private static Set<String> sorted(Set<String>... sets) {
        Set<String> all = new TreeSet<>();
        for (Set<String> set : sets) {
            all.addAll(set);
        }
        return all;
    }
}
