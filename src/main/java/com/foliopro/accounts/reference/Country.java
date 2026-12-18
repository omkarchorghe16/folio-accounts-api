package com.foliopro.accounts.reference;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A country the registration form offers. The currency is the one money amounts of its residents are stated in. */
@Entity
@Table(name = "countries")
public class Country {

    @Id
    @Column(length = 5)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected Country() {
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
