package com.pmtflow.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * One Postgres container for the whole test JVM. Flyway migrates it
 * when the Spring context starts.
 */
public abstract class PostgresIntegrationTest {

    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.6");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        jdbc.update("DELETE FROM outbox_event");
        jdbc.update("DELETE FROM ledger_entry");
        jdbc.update("DELETE FROM funds_hold");
        jdbc.update("DELETE FROM stock_reservation");
        jdbc.update("DELETE FROM idempotency_record");
        jdbc.update("""
                UPDATE distributor_balance
                SET available = 100000.0000, held = 0, version = 0
                WHERE distributor_id = 'dist-001'
                """);
        jdbc.update("UPDATE stock_batch SET quantity = 1000 WHERE sku = 'SAE-15W40'");
        jdbc.update("UPDATE stock_batch SET quantity = 500 WHERE sku = 'GREASE-LI'");
    }
}
