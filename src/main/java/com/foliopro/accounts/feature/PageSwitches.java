package com.foliopro.accounts.feature;

import com.foliopro.accounts.common.security.Role;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;

/** The switches of one page: the page itself and each of its markets. Everything is on until an admin turns it off. */
@MappedSuperclass
public abstract class PageSwitches {

    @Column(name = "is_enabled", nullable = false)
    private boolean isEnabled = true;

    @Column(name = "us_enabled", nullable = false)
    private boolean usEnabled = true;

    @Column(name = "india_enabled", nullable = false)
    private boolean indiaEnabled = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    /** The page these switches belong to, for example {@code ipo}. */
    public abstract String getKey();

    /** Whether people of the role may open the page. The row of a web page is for one role, so the role only matters on a phone. */
    public boolean isEnabledFor(Role role) {
        return isEnabled;
    }

    public boolean isMarketEnabled(Market market) {
        return market == Market.US ? usEnabled : indiaEnabled;
    }

    public void setEnabledFor(Role role, boolean enabled, Instant now) {
        this.isEnabled = enabled;
        markUpdated(now);
    }

    protected void markUpdated(Instant now) {
        this.updatedAt = now;
    }

    public void setMarketEnabled(Market market, boolean enabled, Instant now) {
        if (market == Market.US) {
            this.usEnabled = enabled;
        } else {
            this.indiaEnabled = enabled;
        }
        this.updatedAt = now;
    }
}
