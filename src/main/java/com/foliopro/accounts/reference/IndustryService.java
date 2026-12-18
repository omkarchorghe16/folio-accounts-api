package com.foliopro.accounts.reference;

import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** The industries of the investment focus list and the admin changes to them. */
@Service
public class IndustryService {
    private static final String DUPLICATE = "This industry already exists in the sector";

    private final InvestmentIndustryRepository industryRepository;
    private final InvestmentSectorRepository sectorRepository;

    public IndustryService(InvestmentIndustryRepository industryRepository,
            InvestmentSectorRepository sectorRepository) {
        this.industryRepository = industryRepository;
        this.sectorRepository = sectorRepository;
    }

    @Transactional(readOnly = true)
    public List<IndustryResponse> listIndustries() {
        return industryRepository.findAll().stream()
                .map(IndustryResponse::from)
                .sorted(Comparator.comparing(IndustryResponse::sectorName)
                        .thenComparing(IndustryResponse::name))
                .toList();
    }

    @Transactional
    public IndustryResponse createIndustry(IndustryRequest request) {
        InvestmentSector sector = sectorRepository.findById(request.sectorId())
                .orElseThrow(() -> new ResourceNotFoundException("Sector " + request.sectorId() + " not found"));
        String name = request.name().trim();
        if (industryRepository.existsBySectorIdAndNameIgnoreCase(sector.getId(), name)) {
            throw new InvalidRegistrationException(Map.of("name", DUPLICATE));
        }
        InvestmentIndustry industry = new InvestmentIndustry(sector, name);
        industry.setActive(request.isActive() == null || request.isActive());
        return IndustryResponse.from(industryRepository.save(industry));
    }

    @Transactional
    public IndustryResponse updateIndustry(Long industryId, IndustryRequest request) {
        InvestmentIndustry industry = industryRepository.findById(industryId)
                .orElseThrow(() -> new ResourceNotFoundException("Industry " + industryId + " not found"));
        String name = request.name().trim();
        boolean isRenamed = !industry.getName().equalsIgnoreCase(name);
        if (isRenamed && industryRepository.existsBySectorIdAndNameIgnoreCase(industry.getSector().getId(), name)) {
            throw new InvalidRegistrationException(Map.of("name", DUPLICATE));
        }
        industry.setName(name);
        if (request.isActive() != null) {
            industry.setActive(request.isActive());
        }
        return IndustryResponse.from(industry);
    }
}
