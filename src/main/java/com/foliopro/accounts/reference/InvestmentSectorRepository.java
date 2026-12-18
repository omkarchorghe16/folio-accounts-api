package com.foliopro.accounts.reference;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvestmentSectorRepository extends JpaRepository<InvestmentSector, Long> {

    List<InvestmentSector> findAllByOrderBySortOrderAscNameAsc();
}
