package com.foliopro.accounts.registration;

import com.foliopro.accounts.reference.CountryRepository;
import com.foliopro.accounts.reference.InvestmentIndustry;
import com.foliopro.accounts.reference.InvestmentIndustryRepository;
import com.foliopro.accounts.reference.InvestmentSectorRepository;
import com.foliopro.accounts.reference.ProfessionRepository;
import com.foliopro.accounts.reference.State;
import com.foliopro.accounts.reference.StateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Builds the lists of the registration form from the reference tables; hidden entries are left out. */
@Service
public class RegistrationOptionsService {

    private final ProfessionRepository professionRepository;
    private final CountryRepository countryRepository;
    private final StateRepository stateRepository;
    private final InvestmentSectorRepository sectorRepository;
    private final InvestmentIndustryRepository industryRepository;

    public RegistrationOptionsService(ProfessionRepository professionRepository, CountryRepository countryRepository,
            StateRepository stateRepository, InvestmentSectorRepository sectorRepository,
            InvestmentIndustryRepository industryRepository) {
        this.professionRepository = professionRepository;
        this.countryRepository = countryRepository;
        this.stateRepository = stateRepository;
        this.sectorRepository = sectorRepository;
        this.industryRepository = industryRepository;
    }

    @Transactional(readOnly = true)
    public RegistrationOptionsResponse getOptions() {
        List<RegistrationOptionsResponse.ProfessionOption> professions = professionRepository
                .findByIsActiveTrueOrderBySortOrderAscNameAsc().stream()
                .map(profession -> new RegistrationOptionsResponse.ProfessionOption(profession.getId(),
                        profession.getName()))
                .toList();
        Map<String, List<RegistrationOptionsResponse.StateOption>> statesByCountry = stateRepository.findAllOrdered()
                .stream()
                .collect(Collectors.groupingBy(State::getCountryCode, Collectors.mapping(
                        state -> new RegistrationOptionsResponse.StateOption(state.getCode(), state.getName()),
                        Collectors.toList())));
        List<RegistrationOptionsResponse.CountryOption> countries = countryRepository
                .findAllByOrderBySortOrderAscNameAsc().stream()
                .map(country -> new RegistrationOptionsResponse.CountryOption(country.getCode(), country.getName(),
                        country.getCurrencyCode(), statesByCountry.getOrDefault(country.getCode(), List.of())))
                .toList();
        Map<Long, List<RegistrationOptionsResponse.IndustryOption>> industriesBySector = industryRepository
                .findByIsActiveTrueOrderByNameAsc().stream()
                .collect(Collectors.groupingBy(industry -> industry.getSector().getId(), Collectors.mapping(
                        (InvestmentIndustry industry) -> new RegistrationOptionsResponse.IndustryOption(
                                industry.getId(), industry.getName()), Collectors.toList())));
        List<RegistrationOptionsResponse.SectorOption> sectors = sectorRepository
                .findAllByOrderBySortOrderAscNameAsc().stream()
                .map(sector -> new RegistrationOptionsResponse.SectorOption(sector.getId(), sector.getName(),
                        industriesBySector.getOrDefault(sector.getId(), List.of())))
                .filter(sector -> !sector.industries().isEmpty())
                .toList();
        return new RegistrationOptionsResponse(professions, countries, sectors);
    }
}
