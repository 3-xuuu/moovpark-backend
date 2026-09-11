package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import com.moovpark.moovparkbackend.utils.PhoneBlindIndex;
import com.moovpark.moovparkbackend.utils.PiiCipher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Backfill 1 lần cho blind index PII (V20260911_01 + _02): row cũ có cột
 * plaintext và {@code *_hash IS NULL} → tính hash + mã hoá luôn cột gốc.
 *
 * <ul>
 *   <li>parents.phone  → phone_hash + phone_tail</li>
 *   <li>users.username → username_hash ; users.email → email_hash</li>
 *   <li>parents.email  → email_hash</li>
 *   <li>teachers.email → email_hash</li>
 *   <li>V20260911_03: investments / affiliate_accounts / talent_profiles /
 *       talent_otp_codes / meeting_bookings / partners: email → email_hash, kèm mã
 *       hoá phone/address cùng row (không có hash riêng, dùng email_hash làm mốc
 *       "đã xử lý"). success_managers + staffs fallback không có tra cứu → mã hoá
 *       lười qua converter khi ghi lại, không backfill.</li>
 *   <li>V20260911_04: leads.parent_phone/parent_email, event_registrations.
 *       customer_phone(+tail)/customer_email. franchise/employer_inquiries,
 *       testimonials: mã hoá lười.</li>
 * </ul>
 *
 * <p>WHY chạy ở boot bằng JDBC thay vì để converter "mã hoá lười" như các cột PII
 * trước? Vì query tìm kiếm/login GIỜ nhìn cột hash trước — row chưa backfill chỉ
 * còn khớp qua vế plain dự phòng (xem UserRepository). Cột address/cccd không có
 * query nào phụ thuộc nên lười được, các cột này thì không.</p>
 *
 * <p>Idempotent: điều kiện {@code hash IS NULL AND cột IS NOT NULL} — boot lần 2
 * không làm gì. Lô 500 để không giữ transaction dài. Fail-open: pii-key chưa cấu
 * hình (dev) → chỉ điền hash, cột gốc giữ plaintext. Lỗi 1 bảng → log, sang bảng
 * kế, KHÔNG chặn boot — vế plain trong query vẫn cứu login.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PiiIndexBackfill implements ApplicationRunner {

    private static final int BATCH = 500;

    private final JdbcTemplate jdbc;
    private final PhoneBlindIndex phoneBlindIndex;
    private final IdentityBlindIndex identityBlindIndex;
    private final PiiCipher piiCipher;

    @Override
    public void run(ApplicationArguments args) {
        // parents.phone: 2 cột index.
        backfill("parents", "phone", "phone_hash",
                "UPDATE parents SET phone = ?, phone_hash = ?, phone_tail = ? WHERE id = ?",
                v -> new Object[]{phoneBlindIndex.hash(v), PhoneBlindIndex.tail(v)});
        // identity: 1 cột index mỗi cột gốc.
        backfill("users", "username", "username_hash",
                "UPDATE users SET username = ?, username_hash = ? WHERE id = ?",
                v -> new Object[]{identityBlindIndex.hash(v)});
        backfill("users", "email", "email_hash",
                "UPDATE users SET email = ?, email_hash = ? WHERE id = ?",
                v -> new Object[]{identityBlindIndex.hash(v)});
        backfill("parents", "email", "email_hash",
                "UPDATE parents SET email = ?, email_hash = ? WHERE id = ?",
                v -> new Object[]{identityBlindIndex.hash(v)});
        backfill("teachers", "email", "email_hash",
                "UPDATE teachers SET email = ?, email_hash = ? WHERE id = ?",
                v -> new Object[]{identityBlindIndex.hash(v)});
        // Portal / đối tác: email có hash, các cột PII khác cùng row mã hoá kèm.
        backfillWithSiblings("investments", "email", "email_hash", List.of("phone", "address"));
        backfillWithSiblings("affiliate_accounts", "email", "email_hash", List.of("phone", "address_line"));
        backfillWithSiblings("talent_profiles", "email", "email_hash", List.of("phone"));
        backfillWithSiblings("talent_otp_codes", "email", "email_hash", List.of());
        backfillWithSiblings("meeting_bookings", "email", "email_hash", List.of("phone"));
        backfillWithSiblings("partners", "email", "email_hash", List.of("phone", "address"));
        // V20260911_04: form public. leads/event_registrations moi cot co hash rieng.
        backfill("leads", "parent_phone", "parent_phone_hash",
                "UPDATE leads SET parent_phone = ?, parent_phone_hash = ? WHERE id = ?",
                v -> new Object[]{phoneBlindIndex.hash(v)});
        backfill("leads", "parent_email", "parent_email_hash",
                "UPDATE leads SET parent_email = ?, parent_email_hash = ? WHERE id = ?",
                v -> new Object[]{identityBlindIndex.hash(v)});
        backfill("event_registrations", "customer_phone", "customer_phone_hash",
                "UPDATE event_registrations SET customer_phone = ?, customer_phone_hash = ?, customer_phone_tail = ? WHERE id = ?",
                v -> new Object[]{phoneBlindIndex.hash(v), PhoneBlindIndex.tail(v)});
        backfill("event_registrations", "customer_email", "customer_email_hash",
                "UPDATE event_registrations SET customer_email = ?, customer_email_hash = ? WHERE id = ?",
                v -> new Object[]{identityBlindIndex.hash(v)});

        // Cột mã hoá KHÔNG có hash marker (không tra cứu): dò row còn plaintext rồi mã hoá.
        // Sau lần đầu, filter SQL trả 0 row → rẻ.
        encryptPlaintext("affiliate_accounts", List.of("bank_name", "bank_account_no", "bank_account_holder", "bank_branch"));
        encryptPlaintext("affiliate_payouts", List.of("bank_info_snapshot"));
        encryptPlaintext("investments", List.of("bank_account_info"));
        encryptPlaintext("success_managers", List.of("email", "phone"));
        encryptPlaintext("staffs", List.of("email", "phone"));
        encryptPlaintext("franchise_inquiries", List.of("phone", "email"));
        encryptPlaintext("employer_inquiries", List.of("email", "phone"));
        encryptPlaintext("testimonials", List.of("customer_email"));
        encryptPlaintext("users", List.of("phone_number"));
        encryptPlaintext("teachers", List.of("phone_number", "address"));
        encryptPlaintext("parents", List.of("address"));
        encryptPlaintext("students", List.of("cccd"));
        // V20260911_06: khach mua ve + thong tin xuat hoa don.
        encryptPlaintext("guest_orders", List.of("guest_phone", "guest_email", "invoice_address", "invoice_email"));
        encryptPlaintext("invoices", List.of("invoice_address", "invoice_email"));
        encryptPlaintext("event_registrations", List.of("invoice_address", "invoice_email"));
        encryptPlaintext("tuition_payment_intents", List.of("invoice_address", "invoice_email"));
        encryptPlaintext("invoice_subscriptions", List.of("email", "address", "phone_number", "billing_address", "invoice_email"));
    }

    /** Ciphertext = Base64(IV 12 + tag 16 + data) → luôn ≥ 40 ký tự Base64 thuần. */
    private static final String CIPHERTEXT_RE = "^[A-Za-z0-9+/]{40,}={0,2}$";

    /**
     * Mã hoá các cột plaintext còn sót ở bảng không có hash marker. Dò bằng regex
     * Base64 trong SQL để chỉ kéo row còn plaintext; trong Java xác nhận lại bằng
     * decrypt (phòng plaintext tình cờ trông như Base64 — vd token dài).
     */
    private void encryptPlaintext(String table, List<String> columns) {
        if (!piiCipher.isConfigured()) return; // dev không khoá → giữ plaintext như converter.
        try {
            String anyPlain = columns.stream()
                    .map(c -> "(" + c + " IS NOT NULL AND " + c + " <> '' AND " + c + " !~ '" + CIPHERTEXT_RE + "')")
                    .reduce((a, b) -> a + " OR " + b).orElseThrow();
            String setCols = columns.stream().map(c -> c + " = ?").reduce((a, b) -> a + ", " + b).orElseThrow();
            int total = 0;
            while (true) {
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT id, " + String.join(", ", columns) + " FROM " + table +
                        " WHERE " + anyPlain + " ORDER BY id LIMIT " + BATCH);
                if (rows.isEmpty()) break;
                List<Object[]> params = rows.stream().map(r -> {
                    Object[] p = new Object[columns.size() + 1];
                    for (int i = 0; i < columns.size(); i++) {
                        String v = (String) r.get(columns.get(i));
                        p[i] = (v == null || v.isBlank() || isCiphertext(v)) ? v : piiCipher.encrypt(v);
                    }
                    p[p.length - 1] = ((Number) r.get("id")).intValue();
                    return p;
                }).toList();
                jdbc.batchUpdate("UPDATE " + table + " SET " + setCols + " WHERE id = ?", params);
                total += rows.size();
                if (rows.size() < BATCH) break;
            }
            if (total > 0) log.info("PII encrypt-plaintext backfill {} {}: {} row", table, columns, total);
        } catch (Exception e) {
            log.error("PII encrypt-plaintext backfill {} lỗi — bỏ qua, converter sẽ mã hoá lười khi ghi lại.", table, e);
        }
    }

    private boolean isCiphertext(String v) {
        if (!v.matches(CIPHERTEXT_RE)) return false;
        try { piiCipher.decrypt(v); return true; } catch (Exception e) { return false; }
    }

    /**
     * Mã hoá {@code column} + điền {@code hashColumn}, đồng thời mã hoá các cột
     * {@code siblings} (không có hash riêng) của cùng row. Sibling NULL/rỗng giữ nguyên.
     */
    private void backfillWithSiblings(String table, String column, String hashColumn, List<String> siblings) {
        try {
            String selectCols = siblings.isEmpty() ? "" : ", " + String.join(", ", siblings);
            String setSiblings = siblings.stream().map(c -> ", " + c + " = ?").reduce("", String::concat);
            String updateSql = "UPDATE " + table + " SET " + column + " = ?, " + hashColumn + " = ?" + setSiblings + " WHERE id = ?";
            int total = 0;
            while (true) {
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT id, " + column + " AS v" + selectCols + " FROM " + table +
                        " WHERE " + hashColumn + " IS NULL AND " + column + " IS NOT NULL AND " + column + " <> '' " +
                        "ORDER BY id LIMIT " + BATCH);
                if (rows.isEmpty()) break;

                List<Object[]> params = rows.stream().map(r -> {
                    String plain = (String) r.get("v");
                    Object[] p = new Object[3 + siblings.size()];
                    p[0] = piiCipher.isConfigured() ? piiCipher.encrypt(plain) : plain;
                    p[1] = identityBlindIndex.hash(plain);
                    for (int i = 0; i < siblings.size(); i++) {
                        String sv = (String) r.get(siblings.get(i));
                        p[2 + i] = (sv == null || sv.isBlank() || !piiCipher.isConfigured()) ? sv : piiCipher.encrypt(sv);
                    }
                    p[p.length - 1] = ((Number) r.get("id")).intValue();
                    return p;
                }).toList();

                jdbc.batchUpdate(updateSql, params);
                total += rows.size();
                if (rows.size() < BATCH) break;
            }
            if (total > 0) {
                log.info("PII blind index backfill {}.{} (+{}): {} row ({})", table, column, siblings, total,
                        piiCipher.isConfigured() ? "đã mã hoá" : "GIỮ plaintext — pii-key chưa cấu hình");
            }
        } catch (Exception e) {
            log.error("PII blind index backfill {}.{} lỗi — bỏ qua, app vẫn boot; row cũ khớp qua vế plain dự phòng.",
                    table, column, e);
        }
    }

    /**
     * @param indexValues plaintext → các giá trị index (theo thứ tự "?" sau cột gốc,
     *                    trước id trong {@code updateSql})
     */
    private void backfill(String table, String column, String hashColumn, String updateSql,
                          Function<String, Object[]> indexValues) {
        try {
            int total = 0;
            while (true) {
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT id, " + column + " AS v FROM " + table +
                        " WHERE " + hashColumn + " IS NULL AND " + column + " IS NOT NULL AND " + column + " <> '' " +
                        "ORDER BY id LIMIT " + BATCH);
                if (rows.isEmpty()) break;

                List<Object[]> params = rows.stream().map(r -> {
                    Integer id = ((Number) r.get("id")).intValue();
                    String plain = (String) r.get("v");
                    String stored = piiCipher.isConfigured() ? piiCipher.encrypt(plain) : plain;
                    Object[] idx = indexValues.apply(plain);
                    Object[] p = new Object[idx.length + 2];
                    p[0] = stored;
                    System.arraycopy(idx, 0, p, 1, idx.length);
                    p[p.length - 1] = id;
                    return p;
                }).toList();

                jdbc.batchUpdate(updateSql, params);
                total += rows.size();
                if (rows.size() < BATCH) break;
            }
            if (total > 0) {
                log.info("PII blind index backfill {}.{}: {} row ({})", table, column, total,
                        piiCipher.isConfigured() ? "đã mã hoá" : "GIỮ plaintext — pii-key chưa cấu hình");
            }
        } catch (Exception e) {
            log.error("PII blind index backfill {}.{} lỗi — bỏ qua, app vẫn boot; row cũ khớp qua vế plain dự phòng.",
                    table, column, e);
        }
    }
}
