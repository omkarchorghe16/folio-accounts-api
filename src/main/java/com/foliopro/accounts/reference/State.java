package com.foliopro.accounts.reference;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.Objects;

/** A state or union territory of a country that has them (the United States and India). */
@Entity
@Table(name = "states")
public class State {

    @EmbeddedId
    private StateId id;

    @Column(nullable = false, length = 80)
    private String name;

    protected State() {
    }

    public StateId getId() {
        return id;
    }

    public String getCountryCode() {
        return id.countryCode;
    }

    public String getCode() {
        return id.code;
    }

    public String getName() {
        return name;
    }

    @Embeddable
    public static class StateId implements Serializable {

        @Column(name = "country_code", length = 5)
        private String countryCode;

        @Column(length = 10)
        private String code;

        protected StateId() {
        }

        public StateId(String countryCode, String code) {
            this.countryCode = countryCode;
            this.code = code;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof StateId stateId
                    && Objects.equals(countryCode, stateId.countryCode) && Objects.equals(code, stateId.code);
        }

        @Override
        public int hashCode() {
            return Objects.hash(countryCode, code);
        }
    }
}
