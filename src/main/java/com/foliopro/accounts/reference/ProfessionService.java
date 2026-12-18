package com.foliopro.accounts.reference;

import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** The professions behind the registration form and the admin endpoints that change them. */
@Service
public class ProfessionService {
    private static final int LAST = 10_000;

    private final ProfessionRepository professionRepository;

    public ProfessionService(ProfessionRepository professionRepository) {
        this.professionRepository = professionRepository;
    }

    @Transactional(readOnly = true)
    public List<ProfessionResponse> listProfessions() {
        return professionRepository.findAllByOrderBySortOrderAscNameAsc().stream()
                .map(ProfessionResponse::from)
                .toList();
    }

    @Transactional
    public ProfessionResponse createProfession(ProfessionRequest request) {
        String name = request.name().trim();
        if (professionRepository.existsByNameIgnoreCase(name)) {
            throw new InvalidRegistrationException(Map.of("name", "This profession already exists"));
        }
        Profession profession = new Profession(name, request.sortOrder() == null ? LAST : request.sortOrder());
        profession.setActive(request.isActive() == null || request.isActive());
        return ProfessionResponse.from(professionRepository.save(profession));
    }

    @Transactional
    public ProfessionResponse updateProfession(Long professionId, ProfessionRequest request) {
        Profession profession = professionRepository.findById(professionId)
                .orElseThrow(() -> new ResourceNotFoundException("Profession " + professionId + " not found"));
        String name = request.name().trim();
        if (!profession.getName().equalsIgnoreCase(name) && professionRepository.existsByNameIgnoreCase(name)) {
            throw new InvalidRegistrationException(Map.of("name", "This profession already exists"));
        }
        profession.setName(name);
        if (request.sortOrder() != null) {
            profession.setSortOrder(request.sortOrder());
        }
        if (request.isActive() != null) {
            profession.setActive(request.isActive());
        }
        return ProfessionResponse.from(profession);
    }
}
