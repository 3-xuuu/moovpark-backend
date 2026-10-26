package com.moovpark.moovparkbackend.services.executive;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V109 backfills cash movement only where it is provable: registration and session top-up rows of a root that never held tuition
 * credit. The script runs against temporary stand-ins for the two tables, inside the test transaction.
 */
@SpringBootTest @ActiveProfiles("test") @Transactional
class CashMovementBackfillMigrationIT {
    @Autowired JdbcTemplate jdbc;

    private void row(int root, String type, String gross) {
        jdbc.update("INSERT INTO revenue_ledger(complex_id,source_type,gross_amount) VALUES (?,?,?)", root, type, new BigDecimal(gross));
    }

    private BigDecimal cash(int root, String type) {
        return jdbc.queryForObject("SELECT cash_movement_amount FROM revenue_ledger WHERE complex_id=? AND source_type=?", BigDecimal.class, root, type);
    }

    @Test void classifiesOnlyRowsOfRootsWithoutAnyTuitionCredit() throws Exception {
        jdbc.execute("CREATE TEMP TABLE revenue_ledger(id SERIAL PRIMARY KEY,complex_id INTEGER,source_type TEXT,gross_amount NUMERIC(18,2),cash_movement_amount NUMERIC(18,2)) ON COMMIT DROP");
        jdbc.execute("CREATE TEMP TABLE tuition_credit_ledger(id SERIAL PRIMARY KEY,root_tenant_id INTEGER) ON COMMIT DROP");
        jdbc.update("INSERT INTO tuition_credit_ledger(root_tenant_id) VALUES (2)");
        row(1, "REGISTRATION_FEE", "100.00");
        row(1, "MOOVPASS_TOPUP", "40.00");
        row(1, "ENROLLMENT_TRANSFER_IN", "10.00");   // not a source this backfill proves
        row(2, "REGISTRATION_FEE", "100.00");        // root 2 holds tuition credit: cash meaning not provable from gross
        jdbc.update("INSERT INTO revenue_ledger(complex_id,source_type,gross_amount,cash_movement_amount) VALUES (1,'REGISTRATION_FEE',30,0)");

        try (var in = new ClassPathResource("db/migration/V109__classify_legacy_cash_movement.sql").getInputStream()) {
            jdbc.execute(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }

        assertThat(cash(1, "MOOVPASS_TOPUP")).isEqualByComparingTo("40.00");
        assertThat(cash(1, "ENROLLMENT_TRANSFER_IN")).isNull();
        assertThat(cash(2, "REGISTRATION_FEE")).isNull();
        assertThat(jdbc.queryForList("SELECT cash_movement_amount FROM revenue_ledger WHERE complex_id=1 AND source_type='REGISTRATION_FEE' ORDER BY id", BigDecimal.class))
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("100.00"), BigDecimal.ZERO);   // existing explicit evidence is never overwritten
    }
}
