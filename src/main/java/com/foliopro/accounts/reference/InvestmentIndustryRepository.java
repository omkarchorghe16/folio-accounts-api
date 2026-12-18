package com.foliopro.accounts.reference;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvestmentIndustryRepository extends JpaRepository<InvestmentIndustry, Long> {

    List<InvestmentIndustry> findByIsActiveTrueOrderByNameAsc();

    boolean existsBySectorIdAndNameIgnoreCase(Long sectorId, String name);
}
