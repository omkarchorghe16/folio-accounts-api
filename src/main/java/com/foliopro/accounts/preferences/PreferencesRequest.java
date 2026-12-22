package com.foliopro.accounts.preferences;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * The Settings choices. {@code startPage} is a page key such as {@code sectors} (empty or missing: the app's own start
 * page); {@code defaultMarket} is US or INDIA; {@code dateFormat} is DMY (19 Dec 2026), MDY (Dec 19, 2026) or ISO
 * (2026-12-19); {@code numberFormat} is AUTO (by currency), INTERNATIONAL (1,234,567) or INDIAN (12,34,567);
 * {@code aiProvider} is GEMINI, GROQ or CLAUDE (the paid one, for admins; the market feed refuses anyone else); {@code theme} is DARK or LIGHT (missing: unchanged).
 */
public record PreferencesRequest(
        String startPage,
        @NotNull @Pattern(regexp = "US|INDIA", message = "must be US or INDIA") String defaultMarket,
        @NotNull Boolean hideAmounts,
        @NotNull @Pattern(regexp = "DMY|MDY|ISO", message = "must be DMY, MDY or ISO") String dateFormat,
        @NotNull @Pattern(regexp = "AUTO|INTERNATIONAL|INDIAN", message = "must be AUTO, INTERNATIONAL or INDIAN")
        String numberFormat,
        @NotNull Boolean compactTables,
        @NotNull @Pattern(regexp = "GEMINI|GROQ|CLAUDE", message = "must be GEMINI, GROQ or CLAUDE") String aiProvider,
        @Pattern(regexp = "DARK|LIGHT", message = "must be DARK or LIGHT") String theme) {
}
