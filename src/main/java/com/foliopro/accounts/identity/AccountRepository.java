package com.foliopro.accounts.identity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Account> findByUsernameIgnoreCase(String username);

    boolean existsByRole(String role);

    List<Account> findByRoleOrderByIdAsc(String role);
}
