package com.moovpark.moovparkbackend;

import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Canh schema thật của {@code revenue_ledger} (Flyway V0 → V6) cho L3.
 *
 * <p>Cột {@code source_type} có CHECK constraint liệt kê cứng các giá trị enum. Thêm giá
 * trị vào {@link RevenueSourceType} mà quên migration thì mọi lần ghi loại mới sẽ vỡ ở
 * prod — và vì ghi ledger nằm CÙNG transaction với xác nhận thanh toán, khách sẽ không
 * xác nhận được đơn. Test đầu bắt lỗi đó ngay ở đây.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RevenueLedgerSchemaIT {

    private static final String V6 = "db/migration/V6__revenue_ledger_guest_order_event_ticket.sql";
    private static final String V7 = "db/migration/V7__payment_custodian.sql";

    @Autowired RevenueLedgerRepository ledgerRepository;
    @Autowired RevenueLedgerService revenueLedgerService;
    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("Mọi giá trị RevenueSourceType đều qua được CHECK constraint của DB")
    void everySourceType_isAcceptedByTheDatabase() {
        for (RevenueSourceType type : RevenueSourceType.values()) {
            RevenueLedger entry = RevenueLedger.builder()
                    .occurredAt(LocalDateTime.now())
                    .complexId(1)
                    .sourceType(type)
                    .sourceRefId(1)
                    .grossAmount(BigDecimal.ONE)
                    .commissionRate(BigDecimal.ZERO)
                    .zoneNet(BigDecimal.ZERO)
                    .complexNet(BigDecimal.ONE)
                    .build();
            assertThatCode(() -> ledgerRepository.saveAndFlush(entry))
                    .as("source_type %s bị CHECK constraint từ chối — thiếu migration?", type)
                    .doesNotThrowAnyException();
        }
    }

    @Test
    @DisplayName("Backfill V6 + V7: ghi đúng người bán/người giữ, bỏ đơn chưa thu/đã huỷ/miễn phí, chạy lại không trùng")
    void v6Backfill_creditsSellers_skipsNonRevenue_andIsRerunnable() {
        // Bỏ kiểm FK (event_id → events) để khỏi dựng cả sự kiện; chỉ trong transaction này.
        jdbc.execute("SET LOCAL session_replication_role = replica");
        int root = insertPartner("COMPLEX", null);
        int branch = insertPartner("PARTNER", root);
        int paidOrder = insertGuestOrder(root, "CONFIRMED", "200000");
        int pendingOrder = insertGuestOrder(root, "PENDING", "150000");
        int branchEvent = insertEventRegistration(branch, "CONFIRMED", new BigDecimal("300000"));
        int cancelledEvent = insertEventRegistration(branch, "CANCELLED", new BigDecimal("300000"));
        int freeEvent = insertEventRegistration(branch, "CONFIRMED", null);

        runScript(V6);
        runScript(V6);
        runScript(V7);

        List<Map<String, Object>> order = ledgerRows("GUEST_ORDER", paidOrder);
        assertThat(order).hasSize(1);
        assertThat(order.get(0).get("complex_id")).isEqualTo(root);
        assertThat(order.get(0).get("zone_id")).isNull();
        assertThat((BigDecimal) order.get(0).get("complex_net")).isEqualByComparingTo("200000");
        assertThat((BigDecimal) order.get(0).get("zone_net")).isEqualByComparingTo("0");
        // V7: vé website luôn về root → suy ra chắc chắn người giữ tiền.
        assertThat(order.get(0).get("custodian_node_id")).isEqualTo(root);

        List<Map<String, Object>> event = ledgerRows("EVENT_TICKET", branchEvent);
        assertThat(event).hasSize(1);
        assertThat(event.get(0).get("complex_id")).isEqualTo(root);
        assertThat(event.get(0).get("zone_id")).isEqualTo(branch);
        assertThat((BigDecimal) event.get(0).get("zone_net")).isEqualByComparingTo("300000");
        assertThat((BigDecimal) event.get(0).get("complex_net")).isEqualByComparingTo("0");
        // V7 KHÔNG đoán: sự kiện cũ có thể thu qua STK chi nhánh hoặc root → để NULL.
        assertThat(event.get(0).get("custodian_node_id")).isNull();

        assertThat(ledgerRows("GUEST_ORDER", pendingOrder)).isEmpty();
        assertThat(ledgerRows("EVENT_TICKET", cancelledEvent)).isEmpty();
        assertThat(ledgerRows("EVENT_TICKET", freeEvent)).isEmpty();
    }

    @Test
    @DisplayName("L5 — tiền chi nhánh bán được chia đúng theo nơi đang giữ, ở cả góc nhìn root lẫn chi nhánh")
    void custodySummary_splitsBranchSalesByWhoHoldsTheMoney() {
        int root = insertPartner("COMPLEX", null);
        int branch = insertPartner("PARTNER", root);
        saveLedger(root, branch, RevenueSourceType.EVENT_TICKET, "100", branch);        // CN tự giữ
        saveLedger(root, branch, RevenueSourceType.REGISTRATION_FEE, "300", root);      // root giữ hộ
        saveLedger(root, branch, RevenueSourceType.REGISTRATION_FEE, "50", null);       // trước V7
        saveLedger(root, branch, RevenueSourceType.REGISTRATION_REVERSAL, "-300", root); // huỷ ≠ hoàn tiền
        saveLedger(root, null, RevenueSourceType.GUEST_ORDER, "999", root);             // root tự bán

        LocalDate today = LocalDate.now();
        for (int viewer : List.of(root, branch)) {
            var custody = revenueLedgerService.getSummaryForPartner(viewer, today, today).custody();
            assertThat(custody).as("viewer %d", viewer).singleElement().satisfies(row -> {
                assertThat(row.branchId()).isEqualTo(branch);
                assertThat(row.heldByBranch()).isEqualByComparingTo("100");
                assertThat(row.heldByRoot()).isEqualByComparingTo("300");
                assertThat(row.unknown()).isEqualByComparingTo("50");
                assertThat(row.collected()).isEqualByComparingTo("450");
            });
        }
    }

    private void saveLedger(int root, Integer zone, RevenueSourceType type, String gross, Integer custodian) {
        BigDecimal amount = new BigDecimal(gross);
        ledgerRepository.saveAndFlush(RevenueLedger.builder()
                .occurredAt(LocalDateTime.now())
                .complexId(root)
                .zoneId(zone)
                .sourceType(type)
                .sourceRefId(1)
                .grossAmount(amount)
                .commissionRate(BigDecimal.ZERO)
                .zoneNet(zone != null ? amount : BigDecimal.ZERO)
                .complexNet(zone != null ? BigDecimal.ZERO : amount)
                .custodianNodeId(custodian)
                .build());
    }

    private void runScript(String path) {
        jdbc.execute((ConnectionCallback<Void>) con -> {
            ScriptUtils.executeSqlScript(con, new ClassPathResource(path));
            return null;
        });
    }

    private List<Map<String, Object>> ledgerRows(String type, int refId) {
        return jdbc.queryForList(
                "SELECT complex_id, zone_id, zone_net, complex_net, custodian_node_id FROM revenue_ledger "
                        + "WHERE source_type = ? AND source_ref_id = ?", type, refId);
    }

    private int insertPartner(String type, Integer parentId) {
        return jdbc.queryForObject(
                // is_verified: cột nullable nhưng entity map vào boolean nguyên thuỷ — để NULL thì
                // Hibernate không đọc lại được partner (test custody đi qua findById).
                "INSERT INTO partners (name, partner_type, parent_id, is_verified) VALUES (?, ?, ?, false) RETURNING id",
                Integer.class, "IT " + type, type, parentId);
    }

    private int insertGuestOrder(int partnerId, String status, String amount) {
        return jdbc.queryForObject("""
                INSERT INTO guest_orders (currency_code, guest_name, guest_phone, invoice_requested, order_code,
                                          partner_id, pass_type, quantity, status, total_amount, unit_price)
                VALUES ('VND', 'Guest', '0900000000', false, ?, ?, 1, 1, ?, ?, ?) RETURNING id
                """, Integer.class, "IT-" + UUID.randomUUID(), partnerId, status,
                new BigDecimal(amount), new BigDecimal(amount));
    }

    private int insertEventRegistration(int partnerId, String status, BigDecimal amount) {
        return jdbc.queryForObject("""
                INSERT INTO event_registrations (checked_in_count, customer_name, customer_phone, event_id,
                                                 invoice_requested, number_of_people, partner_id, status,
                                                 amount, confirmed_at)
                VALUES (0, 'Customer', '0900000000', 0, false, 1, ?, ?, ?, now()) RETURNING id
                """, Integer.class, partnerId, status, amount);
    }
}
