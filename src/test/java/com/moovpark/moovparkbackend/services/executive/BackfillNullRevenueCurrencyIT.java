package com.moovpark.moovparkbackend.services.executive;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V188 gives unknown-currency ledger rows the owning tenant's currency (TC-E-13/E-15/H-01). The migration script is
 * replayed here inside the test transaction on rows that look like the prod ones: zero-amount REGISTRATION_FEE rows
 * and their reversals, plus a tenant with no country that must stay untouched.
 */
@SpringBootTest @ActiveProfiles("test") @Transactional
class BackfillNullRevenueCurrencyIT {
    @Autowired JdbcTemplate jdbc;

    int root;
    int branch;

    @BeforeEach void fixtures() {
        root = jdbc.queryForObject("INSERT INTO partners(name,partner_type,country) VALUES ('Backfill root','CENTER','VN') RETURNING id", Integer.class);
        branch = jdbc.queryForObject("INSERT INTO partners(name,partner_type,country,parent_id) VALUES ('Backfill branch','PARTNER',NULL,?) RETURNING id",
                Integer.class, root);
    }

    private int ledger(int complex, Integer zone, String currency, Integer reverses, String type, String gross) {
        return jdbc.queryForObject("INSERT INTO revenue_ledger(complex_id,zone_id,source_type,source_ref_id,gross_amount,complex_net,zone_net,"
                + "occurred_at,currency_code,reverses_entry_id) VALUES (?,?,?,1,?::numeric,?::numeric,0,now(),?,?) RETURNING id",
                Integer.class, complex, zone, type, gross, gross, currency, reverses);
    }

    private String currency(int id) {
        return jdbc.queryForObject("SELECT currency_code FROM revenue_ledger WHERE id=?", String.class, id);
    }

    private void migrate() throws Exception {
        String script = new ClassPathResource("db/migration/V188__backfill_null_revenue_currency.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        jdbc.execute(script);
    }

    @Test void nullRowsTakeTheTenantCurrencyAndClassifiedRowsStay() throws Exception {
        int zero = ledger(root, null, null, null, "REGISTRATION_FEE", "0");
        int branchZero = ledger(root, branch, null, null, "REGISTRATION_FEE", "0");
        int original = ledger(root, null, null, null, "REGISTRATION_FEE", "100");
        int pointed = ledger(root, null, null, original, "ENROLLMENT_REFUND", "-40");
        int unlinked = ledger(root, null, null, null, "REGISTRATION_REVERSAL", "-100");
        int usd = ledger(root, null, "USD", null, "REGISTRATION_FEE", "7.5");

        migrate();

        assertThat(currency(zero)).isEqualTo("VND");
        assertThat(currency(branchZero)).isEqualTo("VND");
        assertThat(currency(original)).isEqualTo("VND");
        assertThat(currency(pointed)).isEqualTo("VND");
        assertThat(currency(unlinked)).isEqualTo("VND");
        assertThat(currency(usd)).isEqualTo("USD");
    }

    @Test void tenantWithoutCountryKeepsUnknownCurrencyAndGuardsComeBack() throws Exception {
        int noCountry = jdbc.queryForObject("INSERT INTO partners(name,partner_type) VALUES ('No country','CENTER') RETURNING id", Integer.class);
        int row = ledger(noCountry, null, null, null, "REGISTRATION_FEE", "0");

        migrate();

        assertThat(currency(row)).isNull();
        Integer enabled = jdbc.queryForObject("SELECT COUNT(*) FROM pg_trigger WHERE tgrelid='revenue_ledger'::regclass "
                + "AND tgname IN ('revenue_currency_immutable','revenue_adjustment_currency') AND tgenabled='O'", Integer.class);
        assertThat(enabled).isEqualTo(2);
    }
}
