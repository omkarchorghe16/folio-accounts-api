package com.foliopro.accounts.reference;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProfessionRepository extends JpaRepository<Profession, Long> {

    List<Profession> findAllByOrderBySortOrderAscNameAsc();

    List<Profession> findByIsActiveTrueOrderBySortOrderAscNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
