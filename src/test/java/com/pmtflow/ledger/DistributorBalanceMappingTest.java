package com.pmtflow.ledger;

import com.pmtflow.ledger.persistence.DistributorBalanceRepository;
import com.pmtflow.support.AppPostgresTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves Hibernate can load the Flyway-seeded distributor. {@code ddl-auto=validate}
 * has already checked the entity against the migrated schema.
 */
class DistributorBalanceMappingTest extends AppPostgresTest {

    @Autowired
    DistributorBalanceRepository repository;

    @Test
    void loadsSeededDistributor() {
        var balance = repository.findByDistributorIdAndCurrency("dist-001", "NGN")
                .orElseThrow(() -> new AssertionError(
                        "Seed dist-001/NGN not found — check that V2 was applied"));

        assertThat(balance.getDistributorId()).isEqualTo("dist-001");
        assertThat(balance.getCurrency()).isEqualTo("NGN");
        assertThat(balance.getAvailable()).isEqualByComparingTo(new BigDecimal("100000.0000"));
        assertThat(balance.getHeld()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(balance.getVersion()).isEqualTo(0L);
    }
}
