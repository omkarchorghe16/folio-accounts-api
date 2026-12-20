package com.foliopro.accounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Runs the application the way production does (Flyway migrates the `accounts` schema, Hibernate only validates) on a
 * throwaway PostgreSQL 16 in Docker, so a migration or an entity that H2 accepts but PostgreSQL does not fails here.
 * Skipped when Docker is not running. Tagged `postgres`: `mvn verify -DexcludedGroups=postgres` leaves it out (see the
 * excludedGroups property in pom.xml). The profile is not `test`, which Surefire sets for the H2 tests.
 */
@Tag("postgres")
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
class PostgresMigrationIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void everyMigrationFileIsAppliedAndHibernateValidatesTheEntitiesAgainstIt() throws Exception {
        int migrationFiles = new PathMatchingResourcePatternResolver().getResources("classpath:db/migration/V*.sql").length;
        Integer appliedMigrations = jdbc.queryForObject("SELECT COUNT(*) FROM accounts.flyway_schema_history WHERE success AND version IS NOT NULL", Integer.class);
        assertEquals(migrationFiles, appliedMigrations);
    }

    @Test
    void aRegisteredPersonSignsInAndASecondRegistrationWithTheSameEmailIsRefused() throws Exception {
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);

        assertTrue(TestAccounts.login(mvc, email).hasNonNull("accessToken"));
        mvc.perform(post("/api/v1/registration").contentType("application/json")
                        .content(TestAccounts.registrationJson(email, TestAccounts.firstIndustryId(mvc))))
                .andExpect(status().isConflict());
    }

    @Test
    void theAdminAccountIsSeededAndSignsIn() throws Exception {
        assertTrue(TestAccounts.adminToken(mvc).length() > 20);
    }
}
