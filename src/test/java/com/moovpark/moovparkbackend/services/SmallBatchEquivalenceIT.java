package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.PlanPricing;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PlanPricingRepository;
import com.moovpark.moovparkbackend.repositories.PortalRoiAssumptionRepository;
import com.moovpark.moovparkbackend.services.portal.InvestmentAccessGuard;
import com.moovpark.moovparkbackend.services.portal.PortalRoiService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Các chỗ P2 đổi từ "1 câu mỗi phần tử" sang nạp theo lô phải cho cùng kết quả với đường cũ
 * (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.12): giá gói, lọc hồ sơ đầu tư theo lãnh thổ,
 * bộ giả định ROI.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SmallBatchEquivalenceIT {

    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired PlanPricingRepository pricingRepository;
    @Autowired InvestmentAccessGuard investmentAccessGuard;
    @Autowired PortalRoiService portalRoiService;
    @Autowired PortalRoiAssumptionRepository assumptionRepository;

    @Test
    @DisplayName("Giá active theo lô = findActiveByPlanId từng gói, ở nhiều mốc thời gian")
    void planPricingBatch_matchesPerPlan() {
        LocalDateTime t0 = LocalDateTime.of(2026, 1, 1, 0, 0);
        int current = plan("P2_CURRENT");
        pricing(current, t0.minusYears(1), t0, 100);           // đã hết hạn tại t0 (validTo loại trừ)
        pricing(current, t0, null, 200);                        // đang hiệu lực
        int future = plan("P2_FUTURE");
        pricing(future, t0.plusMonths(6), null, 300);           // chưa tới ngày
        int none = plan("P2_NONE");
        int closed = plan("P2_CLOSED");
        pricing(closed, t0.minusMonths(3), t0.plusMonths(1), 400);
        em.flush();
        em.clear();

        List<Integer> planIds = new ArrayList<>(jdbc.queryForList("SELECT id FROM subscription_plans", Integer.class));
        assertThat(planIds).contains(current, future, none, closed);
        for (LocalDateTime now : List.of(t0.minusDays(1), t0, t0.plusMonths(1), t0.plusMonths(7), LocalDateTime.now())) {
            Map<Integer, PlanPricing> batch = pricingRepository.findActiveByPlanIds(planIds, now);
            for (Integer planId : planIds) {
                Integer single = pricingRepository.findActiveByPlanId(planId, now).map(PlanPricing::getId).orElse(null);
                Integer batched = batch.containsKey(planId) ? batch.get(planId).getId() : null;
                assertThat(batched).as("plan=%s now=%s", planId, now).isEqualTo(single);
            }
        }
        assertThat(pricingRepository.findActiveByPlanIds(List.of(), t0)).isEmpty();
    }

    @Test
    @DisplayName("filterForUser theo lô = forbidden() từng hồ sơ, mọi tổ hợp role/lãnh thổ")
    void investmentFilter_matchesForbidden() {
        jdbc.execute("SET LOCAL session_replication_role = replica");
        territory(9001, "VN", "SYSTEM_SALES");
        territory(9001, "TH", "SYSTEM_ACCOUNTANT");
        territory(9002, "SG", "SYSTEM_ACCOUNTANT");
        territory(9003, "VN", "SYSTEM_ACCOUNTANT");

        List<Investment> all = new ArrayList<>();
        int id = 1;
        for (String country : new String[]{"VN", "vn", "TH", "SG", "MY", null}) {
            for (Long sales : new Long[]{null, 9001L, 9002L, 9999L}) {
                all.add(Investment.builder().id(id++).country(country).assignedSalesId(sales).build());
            }
        }

        List<Set<UserRole>> roleSets = List.of(
                Set.of(UserRole.SYSTEM_SALES),
                Set.of(UserRole.SYSTEM_ACCOUNTANT),
                Set.of(UserRole.SYSTEM_SALES, UserRole.SYSTEM_ACCOUNTANT),
                Set.of(UserRole.SYSTEM_ADMIN),
                Set.of());
        for (int userId : new int[]{9001, 9002, 9003, 9004}) {
            for (Set<UserRole> roles : roleSets) {
                User user = new User();
                user.setId(userId);
                user.setRoles(new HashSet<>(roles));
                List<Integer> expected = all.stream()
                        .filter(inv -> !investmentAccessGuard.forbidden(inv, user)).map(Investment::getId).toList();
                List<Integer> actual = investmentAccessGuard.filterForUser(all, user).stream()
                        .map(Investment::getId).toList();
                assertThat(actual).as("user=%s roles=%s", userId, roles).isEqualTo(expected);
            }
        }
        assertThat(investmentAccessGuard.filterForUser(all, null)).isEmpty();
    }

    @Test
    @DisplayName("Bộ giả định ROI chọn từ danh sách đã nạp = findFirst… theo country rồi '*'")
    void roiAssumptions_matchPerModelLookup() {
        String line = "P2_TEST_LINE";
        assumption(line, "STANDARD", "*", 1);
        assumption(line, "STANDARD", "*", 3);
        assumption(line, "STANDARD", "VN", 2);
        assumption(line, "PREMIUM", "*", 1);
        assumption(line, "PREMIUM", "TH", 5);
        assumption(line, "PREMIUM", "TH", 4);
        em.flush();
        em.clear();

        for (String country : new String[]{"VN", "vn", "TH", "SG", null}) {
            Investment inv = Investment.builder().id(1).productLine(line).country(country).build();
            var responses = portalRoiService.assumptions(inv);
            assertThat(responses).extracting(PortalRoiService.AssumptionResponse::model)
                    .containsExactly("PREMIUM", "STANDARD");
            String key = country == null ? "*" : country.toUpperCase();
            for (var r : responses) {
                Long expected = assumptionRepository
                        .findFirstByProductLineAndModelKeyAndCountryAndActiveTrueOrderByVersionDesc(line, r.model(), key)
                        .or(() -> assumptionRepository
                                .findFirstByProductLineAndModelKeyAndCountryAndActiveTrueOrderByVersionDesc(line, r.model(), "*"))
                        .orElseThrow().getId();
                assertThat(r.id()).as("country=%s model=%s", country, r.model()).isEqualTo(expected);
            }
        }
    }

    private int plan(String code) {
        return jdbc.queryForObject("""
                INSERT INTO subscription_plans (code, display_name, features, is_active, is_purchasable, min_partners, sort_order)
                VALUES (?, ?, '[]'::jsonb, true, true, 1, 999) RETURNING id
                """, Integer.class, code, code);
    }

    private void pricing(int planId, LocalDateTime from, LocalDateTime to, long vnd) {
        jdbc.update("""
                INSERT INTO plan_pricing (plan_id, base_price_vnd, base_price_sgd_cents, discount_percent,
                    extra_partner_price_vnd, extra_partner_price_sgd_cents, student_block_price_vnd,
                    student_block_price_sgd_cents, yearly_discount_percent, valid_from, valid_to)
                VALUES (?, ?, 0, 0, 0, 0, 0, 0, 0, ?, ?)
                """, planId, vnd, from, to);
    }

    private void territory(long userId, String country, String role) {
        jdbc.update("INSERT INTO staff_territories (user_id, country, role, created_at) VALUES (?, ?, ?, now())",
                userId, country, role);
    }

    private void assumption(String line, String model, String country, int version) {
        jdbc.update("""
                INSERT INTO portal_roi_assumption_sets (product_line, model_key, country, version, active, config_json)
                VALUES (?, ?, ?, ?, true, '{}')
                """, line, model, country, version);
    }
}
