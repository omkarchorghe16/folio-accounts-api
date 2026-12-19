package com.foliopro.accounts.preferences;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One account's Settings choices. */
@Entity
@Table(name = "account_preferences")
public class AccountPreferences {

    @Id
    @Column(name = "account_id")
    private Long accountId;

    @Column(name = "start_page", length = 40)
    private String startPage;

    @Column(name = "default_market", nullable = false, length = 5)
    private String defaultMarket = "US";

    @Column(name = "hide_amounts", nullable = false)
    private boolean hideAmounts;

    @Column(name = "date_format", nullable = false, length = 5)
    private String dateFormat = "DMY";

    @Column(name = "number_format", nullable = false, length = 14)
    private String numberFormat = "AUTO";

    @Column(name = "compact_tables", nullable = false)
    private boolean compactTables;

    @Column(name = "ai_provider", nullable = false, length = 10)
    private String aiProvider = "GEMINI";

    @Column(nullable = false, length = 5)
    private String theme = "DARK";

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected AccountPreferences() {
    }

    public AccountPreferences(Long accountId) {
        this.accountId = accountId;
    }

    public String getStartPage() {
        return startPage;
    }

    public String getDefaultMarket() {
        return defaultMarket;
    }

    public boolean isHideAmounts() {
        return hideAmounts;
    }

    public String getDateFormat() {
        return dateFormat;
    }

    public String getNumberFormat() {
        return numberFormat;
    }

    public boolean isCompactTables() {
        return compactTables;
    }

    public String getAiProvider() {
        return aiProvider;
    }

    public String getTheme() {
        return theme;
    }

    public void update(PreferencesRequest request, String startPage) {
        this.startPage = startPage;
        this.defaultMarket = request.defaultMarket();
        this.hideAmounts = request.hideAmounts();
        this.dateFormat = request.dateFormat();
        this.numberFormat = request.numberFormat();
        this.compactTables = request.compactTables();
        this.aiProvider = request.aiProvider();
        // A caller that does not know about themes (an older web app) keeps the current one.
        if (request.theme() != null) {
            this.theme = request.theme();
        }
        this.updatedAt = Instant.now();
    }
}
