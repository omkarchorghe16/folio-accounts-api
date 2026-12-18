package com.foliopro.accounts.reference;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface StateRepository extends JpaRepository<State, State.StateId> {

    @Query("select s from State s where s.id.countryCode = :countryCode order by s.name")
    List<State> findByCountryCode(String countryCode);

    @Query("select s from State s order by s.id.countryCode, s.name")
    List<State> findAllOrdered();

    @Query("select count(s) > 0 from State s where s.id.countryCode = :countryCode")
    boolean existsForCountry(String countryCode);
}
