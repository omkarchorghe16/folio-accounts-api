package com.foliopro.accounts.admin.system;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

/** How the AI analyses of folio-market-feed-svc are doing over a time range, read from Prometheus. */
@Schema(description = "AI analysis timing, outcomes and fallbacks over a range, from Prometheus; empty when Prometheus is not set")
public record AiUsageResponse(Instant checkedAt, String range, boolean prometheusAvailable, Totals totals,
        List<Provider> providers, List<Kind> kinds) {

    /** All providers together. Any value is null when there is no data in the range. */
    public record Totals(Double requests, Double successRatio, Double medianSeconds, Double p95Seconds, Double fallbacks,
            Double modelFallbacks) {
    }

    /** One provider (GEMINI, GROQ): its requests, share that gave an answer, rate limits, time and wait for a free slot. */
    public record Provider(String provider, Double requests, Double successRatio, Double rateLimited, Double medianSeconds,
            Double p95Seconds, Double waitP95Seconds) {
    }

    /** One kind of analysis (sector, stock, etf, ...): how many were started, the share answered and the whole time. */
    public record Kind(String type, Double analyses, Double answeredRatio, Double p95Seconds) {
    }
}
