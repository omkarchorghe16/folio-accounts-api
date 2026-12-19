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

    public void update(String startPage, String defaultMarket, boolean hideAmounts) {
        this.startPage = startPage;
        this.defaultMarket = defaultMarket;
        this.hideAmounts = hideAmounts;
        this.updatedAt = Instant.now();
    }
}
