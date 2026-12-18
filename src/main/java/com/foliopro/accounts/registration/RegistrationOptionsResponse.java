package com.foliopro.accounts.registration;

import java.util.List;

/** The lists the registration form offers. Send the ids and codes back in the registration. */
public record RegistrationOptionsResponse(List<ProfessionOption> professions, List<CountryOption> countries,
        List<SectorOption> sectors) {

    public record ProfessionOption(Long id, String name) {
    }

    /** states is empty for a country without states; then the state is left blank. */
    public record CountryOption(String code, String name, String currencyCode, List<StateOption> states) {
    }

    public record StateOption(String code, String name) {
    }

    public record SectorOption(Long id, String name, List<IndustryOption> industries) {
    }

    public record IndustryOption(Long id, String name) {
    }
}
