package com.moovpark.moovparkbackend.services.executive;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.moovpark.moovparkbackend.services.LegacyRevenueCurrencyAuditService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * V114 lets a root's unknown-currency ledger rows take the reviewed currency exactly once, together with the review row.
 * Runs on the real tables and triggers inside the test transaction; every rejected statement is rolled back to a savepoint.
 */
@SpringBootTest @ActiveProfiles("test") @Transactional
class LegacyRevenueCurrencyReviewMigrationIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired LegacyRevenueCurrencyAuditService auditService;

    int root;
    int actor;

    @BeforeEach void fixtures() {
        root = jdbc.queryForObject("INSERT INTO partners(name,partner_type) VALUES ('Legacy root','CENTER') RETURNING id", Integer.class);
        actor = jdbc.queryForObject("INSERT INTO users(username,password) VALUES (?,'x') RETURNING id", Integer.class,
                "reviewer-" + UUID.randomUUID());
    }

    private int ledger(int complex, String currency, Integer reverses, String gross) {
        return jdbc.queryForObject("INSERT INTO revenue_ledger(complex_id,source_type,source_ref_id,gross_amount,complex_net,zone_net,"
                + "occurred_at,currency_code,reverses_entry_id) VALUES (?,'REGISTRATION_FEE',1,?::numeric,?::numeric,0,now(),?,?) RETURNING id",
                Integer.class, complex, gross, gross, currency, reverses);
    }

    private void review(int rootId, String currency) {
        jdbc.update("INSERT INTO legacy_revenue_currency_reviews(root_id,currency_code,evidence_ref,actor_user_id) VALUES (?,?,'receipts 2026',?)",
                rootId, currency, actor);
    }

    private String currency(int id) {
        return jdbc.queryForObject("SELECT currency_code FROM revenue_ledger WHERE id=?", String.class, id);
    }

    /** Runs a statement that must be rejected and returns the database message. */
    private String rejected(String sql, Object... args) {
        jdbc.execute("SAVEPOINT attempt");
        try {
            jdbc.update(sql, args);
        } catch (DataAccessException e) {
            jdbc.execute("ROLLBACK TO SAVEPOINT attempt");
            return e.getMostSpecificCause().getMessage();
        }
        throw new AssertionError("Statement was accepted: " + sql);
    }

    @Test void auditListsUnknownRowsReversalsAndExistingReview() {
        int original = ledger(root, null, null, "100");
        ledger(root, null, original, "-40");
        int decided = ledger(root, null, null, "10");
        review(root, "VND");
        jdbc.update("UPDATE revenue_ledger SET currency_code='VND' WHERE id=?", decided);

        var audit = auditService.audit(root);

        assertThat(audit.pendingRows()).isEqualTo(2);
        assertThat(audit.pendingReversals()).isEqualTo(1);
        assertThat(audit.sources()).singleElement().satisfies(source -> {
            assertThat(source.sourceType()).isEqualTo("REGISTRATION_FEE");
            assertThat(source.rows()).isEqualTo(2);
        });
        assertThat(audit.review().currencyCode()).isEqualTo("VND");
        assertThat(audit.review().evidenceRef()).isEqualTo("receipts 2026");
    }

    @Test void auditServiceAppliesOneReviewAndRejectsASecond() {
        int original = ledger(root, null, null, "100");
        int reversal = ledger(root, null, original, "-40");

        var applied = auditService.applyReview(root,
                new LegacyRevenueCurrencyAuditService.ReviewRequest("VND", "fake receipts"), actor);

        assertThat(applied.pendingRows()).isZero();
        assertThat(applied.review().currencyCode()).isEqualTo("VND");
        assertThat(currency(original)).isEqualTo("VND");
        assertThat(currency(reversal)).isEqualTo("VND");
        assertThatThrownBy(() -> auditService.applyReview(root,
                new LegacyRevenueCurrencyAuditService.ReviewRequest("USD", "other receipts"), actor))
                .hasMessageContaining("no unknown-currency revenue rows");
    }

    @Test void rejectedReviewNamesTheDatabaseReason() {
        ledger(root, null, null, "100");
        ledger(root, "USD", null, "7.5");

        assertThatThrownBy(() -> auditService.applyReview(root,
                new LegacyRevenueCurrencyAuditService.ReviewRequest("VND", "receipts"), actor))
                .hasMessageContaining("Root already holds revenue rows in another currency");
    }

    @Test void newUnknownRowsAfterAReviewCanBeReviewedAgain() {
        int first = ledger(root, null, null, "100");
        auditService.applyReview(root, new LegacyRevenueCurrencyAuditService.ReviewRequest("VND", "first"), actor);
        int later = ledger(root, null, null, "20");

        var second = auditService.applyReview(root,
                new LegacyRevenueCurrencyAuditService.ReviewRequest("VND", "second batch"), actor);

        assertThat(second.pendingRows()).isZero();
        assertThat(second.review().evidenceRef()).isEqualTo("second batch");
        assertThat(currency(first)).isEqualTo("VND");
        assertThat(currency(later)).isEqualTo("VND");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM legacy_revenue_currency_reviews WHERE root_id=?",
                Integer.class, root)).isEqualTo(2);
    }

    @Test void unknownCurrencyCannotBeAssignedWithoutReview() {
        int row = ledger(root, null, null, "100");

        assertThat(rejected("UPDATE revenue_ledger SET currency_code='VND' WHERE id=?", row)).contains("Transaction currency is immutable");
    }

    @Test void reviewedCurrencyIsAppliedOnceAndThenImmutable() {
        int original = ledger(root, null, null, "100");
        int reversal = ledger(root, null, original, "-40");
        int other = ledger(root, null, null, "10");
        int otherRoot = jdbc.queryForObject("INSERT INTO partners(name,partner_type) VALUES ('Other','CENTER') RETURNING id", Integer.class);
        int untouched = ledger(otherRoot, null, null, "5");

        review(root, "VND");
        // The script's order: originals first, then reversals, so the reversal sees its original's currency.
        jdbc.update("UPDATE revenue_ledger SET currency_code='VND' WHERE complex_id=? AND currency_code IS NULL AND reverses_entry_id IS NULL", root);
        jdbc.update("UPDATE revenue_ledger SET currency_code='VND' WHERE complex_id=? AND currency_code IS NULL AND reverses_entry_id IS NOT NULL", root);
        jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE");

        assertThat(List.of(currency(original), currency(reversal), currency(other))).containsOnly("VND");
        assertThat(currency(untouched)).isNull();
        assertThat(rejected("UPDATE revenue_ledger SET currency_code='USD' WHERE id=?", original)).contains("Transaction currency is immutable");
        assertThat(rejected("UPDATE revenue_ledger SET currency_code=NULL WHERE id=?", original)).contains("Transaction currency is immutable");
        assertThat(rejected("UPDATE revenue_ledger SET currency_code='VND' WHERE id=?", untouched)).contains("Transaction currency is immutable");
    }

    @Test void reviewOnlyAllowsItsOwnCurrency() {
        int row = ledger(root, null, null, "100");
        review(root, "VND");

        assertThat(rejected("UPDATE revenue_ledger SET currency_code='USD' WHERE id=?", row)).contains("Transaction currency is immutable");
    }

    @Test void reversalCannotBeUpdatedBeforeItsOriginal() {
        int original = ledger(root, null, null, "100");
        int reversal = ledger(root, null, original, "-40");
        review(root, "VND");

        assertThat(rejected("UPDATE revenue_ledger SET currency_code='VND' WHERE id=?", reversal)).contains("must match its original");
    }

    @Test void reviewNeedsUnknownRowsAndNoOtherCurrency() {
        assertThat(rejected("INSERT INTO legacy_revenue_currency_reviews(root_id,currency_code,evidence_ref,actor_user_id) VALUES (?,'VND','x',?)", root, actor))
                .contains("unknown-currency");
        ledger(root, null, null, "100");
        ledger(root, "USD", null, "50");

        assertThat(rejected("INSERT INTO legacy_revenue_currency_reviews(root_id,currency_code,evidence_ref,actor_user_id) VALUES (?,'VND','x',?)", root, actor))
                .contains("another currency");
    }

    @Test void reviewWithoutEvidenceOrWithBadCurrencyIsRejected() {
        ledger(root, null, null, "100");

        assertThat(rejected("INSERT INTO legacy_revenue_currency_reviews(root_id,currency_code,evidence_ref,actor_user_id) VALUES (?,'VND','   ',?)", root, actor))
                .contains("evidence_ref");
        assertThat(rejected("INSERT INTO legacy_revenue_currency_reviews(root_id,currency_code,evidence_ref,actor_user_id) VALUES (?,'vnd','x',?)", root, actor))
                .contains("currency_code");
    }

    @Test void reviewMustBeAppliedBeforeCommit() {
        ledger(root, null, null, "100");
        review(root, "VND");

        assertThat(rejected("SET CONSTRAINTS ALL IMMEDIATE")).contains("same transaction");
    }

    @Test void reviewIsImmutable() {
        ledger(root, null, null, "100");
        review(root, "VND");

        assertThat(rejected("UPDATE legacy_revenue_currency_reviews SET currency_code='USD' WHERE root_id=?", root)).contains("immutable");
        assertThat(rejected("DELETE FROM legacy_revenue_currency_reviews WHERE root_id=?", root)).contains("immutable");
    }
}
