package com.foliopro.accounts.auth;

import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminAccountSeederTest {

    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private AdminAccountSeeder seeder;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private MockMvc mvc;

    @Test
    @Transactional
    void theAdminAccountExistsOnceWithAHashedPasswordAndIsNotChangedByASecondRun() {
        Account admin = accountRepository.findByUsernameIgnoreCase("ADMIN").orElseThrow();
        String hash = admin.getPasswordHash();
        // Other tests add admins with other names, so count the seeded account by its name.
        long adminCount = accountRepository.findAll().stream().filter(account -> "admin".equalsIgnoreCase(account.getUsername())).count();

        seeder.run(new DefaultApplicationArguments());

        assertThat(adminCount).isEqualTo(1);
        assertThat(hash).isNotEqualTo("admin").startsWith("$2");
        assertThat(passwordEncoder.matches("admin", hash)).isTrue();
        assertThat(accountRepository.findByUsernameIgnoreCase("admin").orElseThrow().getPasswordHash()).isEqualTo(hash);
        assertThat(admin.getInvestmentFocus()).hasSize(1);
        assertThat(admin.getRiskTolerance()).isEqualTo(50);
    }

    @Test
    void theAdminAccountCannotSignInThroughThePeopleSignIn() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content("{\"email\":\"admin@folio-pro.local\",\"password\":\"admin\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aPersonCannotSignInAsAdminWithTheirEmail() throws Exception {
        mvc.perform(post("/api/v1/auth/admin/login").contentType("application/json")
                        .content("{\"username\":\"admin@folio-pro.local\",\"password\":\"admin\"}"))
                .andExpect(status().isUnauthorized());
    }
}
