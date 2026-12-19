package com.foliopro.accounts.feature;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;


/** One page of the web app that the admin can give to a role or take away from it. */
@Entity
@Table(name = "feature_flags")
public class FeatureFlag {

    @Id
    @Column(name = "feature_key", length = 40)
    private String key;

    @Column(nullable = false, length = 80)
    private String label;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "has_us", nullable = false)
    private boolean hasUs;

    @Column(name = "has_india", nullable = false)
    private boolean hasIndia;

    protected FeatureFlag() {
    }

    public String getKey() {
        return key;
    }

    public String getLabel() {
        return label;
    }

    /** True when the page shows US data and so has a US switch. */
    public boolean hasUs() {
        return hasUs;
    }

    /** True when the page shows India data and so has an India switch. */
    public boolean hasIndia() {
        return hasIndia;
    }
}
