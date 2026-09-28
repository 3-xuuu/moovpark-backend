package com.moovpark.moovparkbackend.services.executive;

import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Regression cho SQLState 42803 xảy ra trên production ở /api/executive/trend. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ExecutiveTrendRepositoryIT {

    private static final int ROOT_ID = 910_001;
    private static final int BRANCH_ID = 910_002;

    @Autowired RevenueLedgerRepository revenueLedgerRepository;
    @Autowired ReviewRepository reviewRepository;
    @Autowired RegistrationRequestRepository registrationRequestRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seed() {
        jdbcTemplate.execute("SET LOCAL session_replication_role = replica");
        jdbcTemplate.update("""
                INSERT INTO revenue_ledger
                    (created_at, updated_at, occurred_at, complex_id, zone_id, source_type,
                     source_ref_id, gross_amount, commission_rate, zone_net, complex_net)
                VALUES (?, ?, ?, ?, ?, 'REGISTRATION_FEE', ?, ?, 0, ?, 0)
                """, at(5), at(5), at(5), ROOT_ID, BRANCH_ID, 991_001,
                new BigDecimal("1200000"), new BigDecimal("1200000"));
        jdbcTemplate.update("""
                INSERT INTO revenue_ledger
                    (created_at, updated_at, occurred_at, complex_id, zone_id, source_type,
                     source_ref_id, gross_amount, commission_rate, zone_net, complex_net)
                VALUES (?, ?, ?, ?, ?, 'REGISTRATION_FEE', ?, ?, 0, ?, 0)
                """, at(20), at(20), at(20), ROOT_ID, BRANCH_ID, 991_002,
                new BigDecimal("800000"), new BigDecimal("800000"));

        jdbcTemplate.update("""
                INSERT INTO reviews
                    (created_at, updated_at, branch_id, parent_id, partner_id, rating,
                     student_id, target_id, target_type)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'CLASS')
                """, at(7), at(7), BRANCH_ID, 992_001, ROOT_ID, 4, 993_001, 994_001);

        jdbcTemplate.update("""
                INSERT INTO registration_requests
                    (partner_id, class_id, student_id, status, confirmed_at, created_at)
                VALUES (?, 1, ?, 'CONFIRMED', ?, ?), (?, 1, ?, 'CONFIRMED', ?, ?)
                """, BRANCH_ID, 995_001, at(8), at(8), BRANCH_ID, 995_002, at(18), at(18));
        jdbcTemplate.update("""
                INSERT INTO revenue_ledger
                    (created_at, updated_at, occurred_at, complex_id, zone_id, source_type,
                     source_ref_id, gross_amount, commission_rate, zone_net, complex_net)
                VALUES (?, ?, ?, ?, ?, 'REGISTRATION_REVERSAL', ?, -1, 0, -1, 0)
                """, at(22), at(22), at(22), ROOT_ID, BRANCH_ID, 991_003);
    }

    @Test
    void revenueTrendGroupsBySelectedBucketWithoutDuplicatingBindExpression() {
        var rows = revenueLedgerRepository.revenueTrend(ROOT_ID, List.of(BRANCH_ID),
                at(1), at(30), "month");

        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.getBranchId()).isEqualTo(BRANCH_ID);
            assertThat(row.getBucket()).isEqualTo(java.time.LocalDate.of(2026, 9, 1));
            assertThat(row.getValue()).isEqualByComparingTo("2000000");
        });
    }

    @Test
    void satisfactionTrendUsesTheSameSafeGrouping() {
        var rows = reviewRepository.ratingTrend(List.of(BRANCH_ID), at(1), at(30), "month");

        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.getBranchId()).isEqualTo(BRANCH_ID);
            assertThat(row.getBucket()).isEqualTo(java.time.LocalDate.of(2026, 9, 1));
            assertThat(row.getValue()).isEqualTo(4d);
        });
    }

    @Test
    void enrollmentTrendSourcesGroupConfirmedAndReversalByTheSameBucket() {
        var confirmed = registrationRequestRepository.confirmedTrend(
                List.of(BRANCH_ID), at(1), at(30), "month");
        var reversed = revenueLedgerRepository.reversalTrend(
                ROOT_ID, List.of(BRANCH_ID), at(1), at(30), "month");

        assertThat(confirmed).singleElement().satisfies(row -> {
            assertThat(row.getBucket()).isEqualTo(java.time.LocalDate.of(2026, 9, 1));
            assertThat(row.getValue()).isEqualTo(2L);
        });
        assertThat(reversed).singleElement().satisfies(row -> {
            assertThat(row.getBucket()).isEqualTo(java.time.LocalDate.of(2026, 9, 1));
            assertThat(row.getValue()).isEqualTo(1L);
        });
    }

    private static LocalDateTime at(int day) {
        return LocalDateTime.of(2026, 9, day, 12, 0);
    }
}
