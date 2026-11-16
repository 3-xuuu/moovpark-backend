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
import org.springframework.transaction.annotation.Propagation;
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
    private static final String V8 = "db/migration/V8__branch_commission.sql";
    private static final String V9 = "db/migration/V9__branch_settlement_periods.sql";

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
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("L5 — tiền chi nhánh bán được chia đúng theo nơi đang giữ, ở cả góc nhìn root lẫn chi nhánh")
    void custodySummary_splitsBranchSalesByWhoHoldsTheMoney() {
        int root = insertPartner("COMPLEX", null);
        // Khu CHO THUÊ: từ P4.3 chỉ đơn vị vận hành mới cầm tiền — khu tự vận hành thì không (ca dưới).
        int branch = insertPartner("PARTNER", root, "THIRD_PARTY");
        try {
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
        } finally {
            deleteCommitted(root, branch);
        }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("P4.3 — khu tự vận hành không có dòng 'tiền đang giữ': tiền của nó là của tổ hợp")
    void selfOperatedZone_hasNoCustodyRow() {
        int root = insertPartner("COMPLEX", null);
        int zone = insertPartner("PARTNER", root); // operated_by mặc định ROOT = khu tự vận hành
        try {
            saveLedger(root, zone, RevenueSourceType.REGISTRATION_FEE, "300", root);

            LocalDate today = LocalDate.now();
            assertThat(revenueLedgerService.getSummaryForPartner(root, today, today).custody()).isEmpty();
            assertThat(revenueLedgerService.getSummaryForPartner(zone, today, today).custody()).isEmpty();
        } finally {
            deleteCommitted(root, zone);
        }
    }

    @Test
    @DisplayName("P3 — query đối soát chạy đúng trên Postgres thật: hoa hồng tính cả dòng đảo, custody thì không")
    void settlementQueries_runOnRealPostgres_withTheRightTreatmentOfReversals() {
        int root = insertPartner("COMPLEX", null);
        int branch = insertPartner("PARTNER", root);
        // Chi nhánh bán 1.000 với hoa hồng 7% (70), rồi huỷ một khoản 200 (hoa hồng −14).
        saveLedgerWithCommission(root, branch, RevenueSourceType.REGISTRATION_FEE, "1000", "70", root);
        saveLedgerWithCommission(root, branch, RevenueSourceType.REGISTRATION_REVERSAL, "-200", "-14", root);
        saveLedger(root, null, RevenueSourceType.GUEST_ORDER, "999", root); // root tự bán

        LocalDateTime from = LocalDate.now().atStartOfDay();
        LocalDateTime to = LocalDate.now().atTime(java.time.LocalTime.MAX);

        var byBranch = ledgerRepository.settlementByBranchComplex(root, from, to);
        assertThat(byBranch).singleElement().satisfies(row -> {
            assertThat((Integer) row[0]).isEqualTo(branch);
            // Dòng đảo ĐƯỢC tính: huỷ đăng ký thì hoa hồng huỷ theo.
            assertThat((BigDecimal) row[1]).isEqualByComparingTo("800");
            assertThat((BigDecimal) row[2]).isEqualByComparingTo("56");
        });

        var forBranch = ledgerRepository.settlementForBranch(branch, from, to);
        assertThat((BigDecimal) forBranch.get(0)[1]).isEqualByComparingTo("56");

        // Custody LOẠI dòng đảo: huỷ không làm tiền rời két của nơi đang giữ.
        var custody = ledgerRepository.custodyByBranchComplex(root,
                java.util.Arrays.stream(RevenueSourceType.values()).filter(RevenueSourceType::isReversal).toList(),
                com.moovpark.moovparkbackend.services.impl.RevenueLedgerServiceImpl.CASH_SOURCES,
                from, to);
        assertThat(custody).singleElement().satisfies(row ->
                assertThat((BigDecimal) row[2]).isEqualByComparingTo("1000"));

        // Root tự bán tách riêng, không lẫn vào số phải đối soát.
        var rootOwn = ledgerRepository.rootOwnSalesComplex(root, from, to);
        assertThat(rootOwn).singleElement().satisfies(row ->
                assertThat((BigDecimal) row[1]).isEqualByComparingTo("999"));
    }

    @Test
    @DisplayName("V8 chạy lại không lỗi và giữ nguyên tỷ lệ đã đặt (idempotent)")
    void v8_isRerunnable_andKeepsExistingRates() {
        int root = insertPartner("COMPLEX", null);
        int branch = insertPartner("PARTNER", root);
        jdbc.update("UPDATE partners SET commission_percent = 7.50 WHERE id = ?", branch);

        assertThatCode(() -> runScript(V8)).doesNotThrowAnyException();

        assertThat(jdbc.queryForObject(
                "SELECT commission_percent FROM partners WHERE id = ?", BigDecimal.class, branch))
                .isEqualByComparingTo("7.50");
        // Mặc định 0 cho node chưa đặt — không NULL, để service không phải tự đoán.
        assertThat(jdbc.queryForObject(
                "SELECT commission_percent FROM partners WHERE id = ?", BigDecimal.class, root))
                .isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("V8 chặn tỷ lệ ngoài khoảng 0-100 ngay ở tầng DB")
    void v8_checkConstraint_rejectsImpossibleRates() {
        int root = insertPartner("COMPLEX", null);

        assertThatCode(() -> jdbc.update("UPDATE partners SET commission_percent = 150 WHERE id = ?", root))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("V9 chạy lại được, và chặn chốt hai lần cùng một kỳ ngay ở tầng DB")
    void v9_isRerunnable_andBlocksDoubleClose() {
        int root = insertPartner("COMPLEX", null);
        int branch = insertPartner("PARTNER", root);

        assertThatCode(() -> runScript(V9)).doesNotThrowAnyException();

        insertSettlementPeriod(root, branch, "2026-09", "CLOSED");
        // Cùng chi nhánh, kỳ khác → hợp lệ.
        insertSettlementPeriod(root, branch, "2026-10", "CLOSED");

        // UNIQUE (branch_id, period): chốt hai lần là hai con số cùng tồn tại, không ai biết
        // dựa vào đâu để chuyển tiền.
        // GOTCHA: phép insert vi phạm phải là câu LỆNH CUỐI của test. Test chạy trong một
        // transaction; Postgres abort cả transaction sau lỗi ràng buộc nên mọi câu sau đó
        // trả 25P02 chứ không phải lỗi thật.
        assertThatCode(() -> insertSettlementPeriod(root, branch, "2026-09", "CLOSED"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("V9 chỉ cho hai trạng thái có dòng: CLOSED và SETTLED (OPEN = chưa có dòng)")
    void v9_statusCheck_rejectsOpenRows() {
        int root = insertPartner("COMPLEX", null);
        int branch = insertPartner("PARTNER", root);

        assertThatCode(() -> insertSettlementPeriod(root, branch, "2026-11", "SETTLED"))
                .doesNotThrowAnyException();
        assertThatCode(() -> insertSettlementPeriod(root, branch, "2026-12", "OPEN"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    private void insertSettlementPeriod(int root, int branch, String period, String status) {
        jdbc.update("INSERT INTO branch_settlement_periods "
                + "(root_id, branch_id, period, seller_gross, commission, held_by_root, "
                + " net_transfer, direction, currency, status, closed_at) "
                + "VALUES (?, ?, ?, 1000, 70, 1000, 930, 'ROOT_PAYS_BRANCH', 'VND', ?, now())",
                root, branch, period, status);
    }

    private void saveLedgerWithCommission(int root, Integer zone, RevenueSourceType type,
                                          String gross, String complexNet, Integer custodian) {
        BigDecimal amount = new BigDecimal(gross);
        BigDecimal rootCut = new BigDecimal(complexNet);
        ledgerRepository.saveAndFlush(RevenueLedger.builder()
                .occurredAt(LocalDateTime.now())
                .complexId(root)
                .zoneId(zone)
                .sourceType(type)
                .sourceRefId(2)
                .grossAmount(amount)
                .cashMovementAmount(amount)
                .commissionRate(new BigDecimal("0.0700"))
                .zoneNet(amount.subtract(rootCut))
                .complexNet(rootCut)
                .custodianNodeId(custodian)
                .currencyCode("VND")
                .build());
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
                .cashMovementAmount(amount)
                .commissionRate(BigDecimal.ZERO)
                .zoneNet(zone != null ? amount : BigDecimal.ZERO)
                .complexNet(zone != null ? BigDecimal.ZERO : amount)
                .custodianNodeId(custodian)
                // C11: tổng hợp một tiền tệ từ chối dòng không rõ tiền tệ.
                .currencyCode("VND")
                .build());
    }

    /**
     * getSummaryForPartner chạy REQUIRES_NEW (snapshot REPEATABLE_READ) nên không thấy dữ liệu chưa commit của test:
     * hai ca custody ghi thật rồi tự dọn ở đây.
     */
    private void deleteCommitted(int root, int child) {
        // Sổ cái là append-only (V154) → dọn dữ liệu test cần bỏ trigger USER trên đúng kết nối này.
        jdbc.execute((ConnectionCallback<Void>) con -> {
            try (var st = con.createStatement()) {
                st.execute("SET session_replication_role = replica");
                st.executeUpdate("DELETE FROM revenue_ledger WHERE complex_id = " + root);
                st.execute("RESET session_replication_role");
            }
            return null;
        });
        jdbc.update("DELETE FROM partners WHERE id = ?", child);
        jdbc.update("DELETE FROM partners WHERE id = ?", root);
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
        return insertPartner(type, parentId, "ROOT");
    }

    /** @param operatedBy V13 — ROOT (mặc định) hoặc THIRD_PARTY (chi nhánh nhượng quyền / khu cho thuê). */
    private int insertPartner(String type, Integer parentId, String operatedBy) {
        return jdbc.queryForObject(
                // is_verified: cột nullable nhưng entity map vào boolean nguyên thuỷ — để NULL thì
                // Hibernate không đọc lại được partner (test custody đi qua findById).
                "INSERT INTO partners (name, partner_type, parent_id, is_verified, operated_by) VALUES (?, ?, ?, false, ?) RETURNING id",
                Integer.class, "IT " + type, type, parentId, operatedBy);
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
