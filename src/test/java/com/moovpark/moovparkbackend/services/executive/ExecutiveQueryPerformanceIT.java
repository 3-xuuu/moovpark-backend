package com.moovpark.moovparkbackend.services.executive;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Đo mục DoD docs/EXECUTIVE_DASHBOARD_PLAN.md §6: <i>"EXPLAIN ANALYZE từng query
 * mới trên dataset prod-like ≥ 20 chi nhánh × 12 tháng; không query nào &gt; 500ms"</i>.
 *
 * <p><b>WHY test này tồn tại thay vì đo thẳng trên prod:</b> đã đo prod thật qua
 * tunnel ngày 24/09/2026 — {@code revenue_ledger} 45 dòng, {@code tuition_charges}
 * 3 dòng, {@code registration_requests} 48 dòng, root lớn nhất 6 chi nhánh, dữ liệu
 * trải đúng 2 tháng. Ở quy mô đó MỌI query đều dưới 0.2ms và Postgres chọn seq scan
 * kể cả khi có index (seq scan rẻ hơn với bảng tí hon) — con số đẹp nhưng KHÔNG trả
 * lời được câu hỏi của §6. Đo ở đây mới đúng thứ §6 hỏi.</p>
 *
 * <p><b>WHY dùng bảng THẬT chứ không bảng giả:</b> plan của Postgres phụ thuộc kiểu
 * cột, index và thống kê của chính bảng đó — bảng "na ná" chỉ cho kết luận na ná.
 * Embedded Postgres của profile test dựng schema bằng ĐÚNG Flyway thật (V0..V4) nên
 * bảng ở đây giống prod tới từng index. FK được tắt bằng
 * {@code session_replication_role = replica} để seed khỏi phải dựng cả cây
 * student/class/parent — FK không tham gia vào plan của SELECT.</p>
 *
 * <p><b>Tag {@code perf}:</b> seed ~200k dòng nên chậm, không cho chạy trong job
 * {@code test} chính. Chạy riêng bằng {@code ./gradlew perfBenchmark}.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
@Tag("perf")
class ExecutiveQueryPerformanceIT {

    /** §6 nói rõ: không query nào quá 500ms. */
    private static final double BUDGET_MS = 500.0;

    private static final int BRANCHES = 20;
    private static final int MONTHS = 12;
    private static final int ROOT_ID = 900_000;

    /**
     * Số chuỗi "hàng xóm" seed thêm vào cùng bảng, NGOÀI chuỗi đang đo.
     *
     * <p><b>WHY bắt buộc phải có:</b> lần chạy đầu (24/09/2026) chỉ seed đúng 1
     * tenant — {@code partner_id IN (20 chi nhánh)} khớp ~80% số dòng, nên Postgres
     * chọn seq scan và index V4 gần như vô tác dụng (29ms có index vs 33ms không).
     * Kết luận đó SAI so với thực tế: bảng prod là multi-tenant, 20 chi nhánh của
     * MỘT chuỗi chỉ là một lát mỏng. Index chỉ thắng khi điều kiện lọc có tính chọn
     * lọc — mà tính chọn lọc đến từ việc có hàng xóm. Seed 1 tenant = đo một cái
     * bảng không tồn tại ngoài đời.</p>
     */
    private static final int NEIGHBOUR_ROOTS = 200;

    @Autowired
    DataSource dataSource;

    @Test
    void everyBranchMatrixQueryStaysUnderBudgetOnProdLikeVolume() throws Exception {
        try (Connection c = dataSource.getConnection()) {
            seed(c);

            System.out.println("\n[PERF] ===== CO index V4 (trang thai sau khi deploy) =====");
            List<Result> withIndex = measureAll(c);

            dropV4Indexes(c);
            System.out.println("\n[PERF] ===== KHONG co index V4 (trang thai prod hom nay) =====");
            List<Result> withoutIndex = measureAll(c);
            recreateV4Indexes(c);

            System.out.println("\n[PERF] ===== TONG HOP =====");
            System.out.printf("%-42s %12s %12s%n", "query", "no-index", "V4-index");
            for (int i = 0; i < withIndex.size(); i++) {
                System.out.printf("%-42s %10.2fms %10.2fms%n",
                        withIndex.get(i).label(), withoutIndex.get(i).ms(), withIndex.get(i).ms());
            }

            List<String> over = new ArrayList<>();
            for (Result r : withIndex) {
                if (r.ms() > BUDGET_MS) {
                    over.add(r.label() + " = " + r.ms() + "ms");
                }
            }
            assertTrue(over.isEmpty(), "Query vuot ngan sach " + BUDGET_MS + "ms cua §6: " + over);
        }
    }

    // ──────────────────────────── seed ────────────────────────────

    private void seed(Connection c) throws Exception {
        try (Statement s = c.createStatement()) {
            // Tắt FK: seed không cần dựng cây student/class/parent thật, và FK
            // không tham gia vào plan của SELECT đang đo.
            s.execute("SET session_replication_role = replica");

            s.execute(String.format(
                    "INSERT INTO revenue_ledger "
                            + "(complex_id, zone_id, gross_amount, zone_net, complex_net, commission_rate, "
                            + " source_type, source_ref_id, occurred_at, created_at, updated_at) "
                            + "SELECT %d, %d + b, "
                            + "       (random()*5000000)::numeric(18,2), "
                            + "       (random()*4000000)::numeric(18,2), "
                            + "       (random()*1000000)::numeric(18,2), 0.1000, "
                            + "       CASE WHEN random() < 0.05 THEN 'REGISTRATION_REVERSAL' ELSE 'REGISTRATION_FEE' END, "
                            + "       n, "
                            + "       CURRENT_TIMESTAMP - (random() * %d || ' days')::interval, "
                            + "       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP "
                            + "FROM generate_series(1, %d) b, generate_series(1, 6000) n",
                    ROOT_ID, ROOT_ID, MONTHS * 30, BRANCHES));

            s.execute(String.format(
                    "INSERT INTO registration_requests "
                            + "(partner_id, class_id, student_id, status, confirmed_at, created_at) "
                            + "SELECT %d + b, 1, n, "
                            + "       CASE WHEN random() < 0.8 THEN 'CONFIRMED' ELSE 'PENDING' END, "
                            + "       CURRENT_TIMESTAMP - (random() * %d || ' days')::interval, "
                            + "       CURRENT_TIMESTAMP "
                            + "FROM generate_series(1, %d) b, generate_series(1, 3000) n",
                    ROOT_ID, MONTHS * 30, BRANCHES));

            // registration_request_id phải DUY NHẤT khi status <> 'CANCELLED'
            // (ux_tuition_charge_active_per_registration) — dùng số thứ tự toàn cục.
            s.execute(String.format(
                    "INSERT INTO tuition_charges "
                            + "(partner_id, registration_request_id, student_id, class_id, "
                            + " base_amount, discount_amount, total_amount, currency_code, status, "
                            + " due_date, created_at) "
                            + "SELECT %d + b, (b - 1) * 3000 + n + 5000000, n, 1, "
                            + "       3000000, 0, (random()*3000000)::numeric(18,2), 'VND', "
                            + "       CASE WHEN random() < 0.6 THEN 'DUE' ELSE 'PAID' END, "
                            + "       (CURRENT_DATE - (random() * %d)::int), "
                            + "       CURRENT_TIMESTAMP "
                            + "FROM generate_series(1, %d) b, generate_series(1, 3000) n",
                    ROOT_ID, MONTHS * 30, BRANCHES));

            seedNeighbourTenants(s);

            s.execute("ANALYZE revenue_ledger");
            s.execute("ANALYZE registration_requests");
            s.execute("ANALYZE tuition_charges");

            report(c, "revenue_ledger");
            report(c, "registration_requests");
            report(c, "tuition_charges");
        }
    }

    /**
     * Hàng xóm: {@value #NEIGHBOUR_ROOTS} chuỗi khác nằm chung bảng, id KHÔNG giao
     * với dải của chuỗi đang đo. Mục đích duy nhất là làm cho lát dữ liệu của chuỗi
     * đang đo trở nên NHỎ so với toàn bảng — đúng như prod.
     */
    private void seedNeighbourTenants(Statement s) throws Exception {
        s.execute(String.format(
                "INSERT INTO revenue_ledger "
                        + "(complex_id, zone_id, gross_amount, zone_net, complex_net, commission_rate, "
                        + " source_type, source_ref_id, occurred_at, created_at, updated_at) "
                        + "SELECT t, t * 10 + (n %% 5), "
                        + "       (random()*5000000)::numeric(18,2), "
                        + "       (random()*4000000)::numeric(18,2), "
                        + "       (random()*1000000)::numeric(18,2), 0.1000, "
                        + "       CASE WHEN random() < 0.05 THEN 'REGISTRATION_REVERSAL' ELSE 'REGISTRATION_FEE' END, "
                        + "       n, "
                        + "       CURRENT_TIMESTAMP - (random() * %d || ' days')::interval, "
                        + "       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP "
                        + "FROM generate_series(1, %d) t, generate_series(1, 5000) n",
                MONTHS * 30, NEIGHBOUR_ROOTS));

        s.execute(String.format(
                "INSERT INTO registration_requests "
                        + "(partner_id, class_id, student_id, status, confirmed_at, created_at) "
                        + "SELECT t * 10 + (n %% 5), 1, n, "
                        + "       CASE WHEN random() < 0.8 THEN 'CONFIRMED' ELSE 'PENDING' END, "
                        + "       CURRENT_TIMESTAMP - (random() * %d || ' days')::interval, "
                        + "       CURRENT_TIMESTAMP "
                        + "FROM generate_series(1, %d) t, generate_series(1, 2500) n",
                MONTHS * 30, NEIGHBOUR_ROOTS));

        s.execute(String.format(
                "INSERT INTO tuition_charges "
                        + "(partner_id, registration_request_id, student_id, class_id, "
                        + " base_amount, discount_amount, total_amount, currency_code, status, "
                        + " due_date, created_at) "
                        + "SELECT t * 10 + (n %% 5), (t - 1) * 2500 + n, n, 1, "
                        + "       3000000, 0, (random()*3000000)::numeric(18,2), 'VND', "
                        + "       CASE WHEN random() < 0.6 THEN 'DUE' ELSE 'PAID' END, "
                        + "       (CURRENT_DATE - (random() * %d)::int), "
                        + "       CURRENT_TIMESTAMP "
                        + "FROM generate_series(1, %d) t, generate_series(1, 2500) n",
                MONTHS * 30, NEIGHBOUR_ROOTS));
    }

    private void report(Connection c, String table) throws Exception {
        try (Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT COUNT(*) FROM " + table)) {
            r.next();
            System.out.println("[PERF][seed] " + table + " = " + r.getLong(1) + " dong");
        }
    }

    // ──────────────────────────── đo ────────────────────────────

    private record Result(String label, double ms) {
    }

    private List<Result> measureAll(Connection c) throws Exception {
        String ids = branchIdList();
        List<Result> out = new ArrayList<>();

        out.add(measure(c, "1. revenue gross theo branch", String.format(
                "SELECT COALESCE(r.zone_id, r.complex_id) AS branchId, "
                        + "       COALESCE(SUM(r.gross_amount) FILTER (WHERE r.occurred_at >= CURRENT_TIMESTAMP - interval '6 months'), 0), "
                        + "       COALESCE(SUM(r.gross_amount) FILTER (WHERE r.occurred_at <  CURRENT_TIMESTAMP - interval '6 months'), 0) "
                        + "FROM revenue_ledger r "
                        + "WHERE r.complex_id = %d "
                        + "  AND COALESCE(r.zone_id, r.complex_id) IN (%s) "
                        + "  AND r.source_type <> 'REGISTRATION_REVERSAL' "
                        + "  AND r.occurred_at >= CURRENT_TIMESTAMP - interval '12 months' "
                        + "GROUP BY COALESCE(r.zone_id, r.complex_id)", ROOT_ID, ids)));

        out.add(measure(c, "2. revenue reversal count theo branch", String.format(
                "SELECT COALESCE(r.zone_id, r.complex_id) AS branchId, COUNT(*) "
                        + "FROM revenue_ledger r "
                        + "WHERE r.complex_id = %d "
                        + "  AND COALESCE(r.zone_id, r.complex_id) IN (%s) "
                        + "  AND r.source_type = 'REGISTRATION_REVERSAL' "
                        + "  AND r.occurred_at >= CURRENT_TIMESTAMP - interval '12 months' "
                        + "GROUP BY COALESCE(r.zone_id, r.complex_id)", ROOT_ID, ids)));

        out.add(measure(c, "3. tuition overdue snapshot theo branch", String.format(
                "SELECT c.partner_id AS branchId, "
                        + "       COALESCE(SUM(c.total_amount) FILTER (WHERE c.due_date < CURRENT_DATE), 0), "
                        + "       COALESCE(SUM(c.total_amount) FILTER (WHERE c.due_date < CURRENT_DATE - 180), 0) "
                        + "FROM tuition_charges c "
                        + "WHERE c.partner_id IN (%s) AND c.status = 'DUE' "
                        + "GROUP BY c.partner_id", ids)));

        out.add(measure(c, "4. registration CONFIRMED theo branch", String.format(
                "SELECT r.partner_id AS branchId, "
                        + "       COUNT(*) FILTER (WHERE r.confirmed_at >= CURRENT_TIMESTAMP - interval '6 months'), "
                        + "       COUNT(*) FILTER (WHERE r.confirmed_at <  CURRENT_TIMESTAMP - interval '6 months') "
                        + "FROM registration_requests r "
                        + "WHERE r.partner_id IN (%s) AND r.status = 'CONFIRMED' "
                        + "  AND r.confirmed_at >= CURRENT_TIMESTAMP - interval '12 months' "
                        + "GROUP BY r.partner_id", ids)));
        return out;
    }

    /**
     * Chạy 3 lần lấy lần nhanh nhất — lần đầu gánh cả cache lạnh của OS/shared
     * buffers, không đại diện cho trạng thái vận hành.
     */
    private Result measure(Connection c, String label, String sql) throws Exception {
        double best = Double.MAX_VALUE;
        String lastPlan = "";
        for (int i = 0; i < 3; i++) {
            StringBuilder plan = new StringBuilder();
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("EXPLAIN (ANALYZE, BUFFERS) " + sql)) {
                while (r.next()) {
                    plan.append(r.getString(1)).append("\n");
                }
            }
            lastPlan = plan.toString();
            for (String line : lastPlan.split("\n")) {
                if (line.contains("Execution Time:")) {
                    best = Math.min(best, Double.parseDouble(
                            line.replaceAll(".*Execution Time:\\s*([0-9.]+).*", "$1")));
                }
            }
        }
        System.out.println("\n[PERF] " + label + " -> " + best + " ms");
        System.out.println("[PERF]   " + firstScanLine(lastPlan));
        return new Result(label, best);
    }

    private String firstScanLine(String plan) {
        for (String line : plan.split("\n")) {
            if (line.contains("Scan")) {
                return line.trim();
            }
        }
        return "(khong thay node Scan)";
    }

    // ──────────────────────── index on/off ────────────────────────

    private void dropV4Indexes(Connection c) throws Exception {
        try (Statement s = c.createStatement()) {
            s.execute("DROP INDEX IF EXISTS idx_tuition_charges_partner_status_due");
            s.execute("DROP INDEX IF EXISTS idx_registration_requests_partner_status_confirmed");
        }
    }

    private void recreateV4Indexes(Connection c) throws Exception {
        try (Statement s = c.createStatement()) {
            s.execute("CREATE INDEX IF NOT EXISTS idx_tuition_charges_partner_status_due "
                    + "ON tuition_charges (partner_id, status, due_date)");
            s.execute("CREATE INDEX IF NOT EXISTS idx_registration_requests_partner_status_confirmed "
                    + "ON registration_requests (partner_id, status, confirmed_at)");
        }
    }

    private String branchIdList() {
        StringBuilder b = new StringBuilder();
        for (int i = 1; i <= BRANCHES; i++) {
            if (i > 1) {
                b.append(",");
            }
            b.append(ROOT_ID + i);
        }
        return b.toString();
    }
}
