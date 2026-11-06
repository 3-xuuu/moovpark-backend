package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.finance.AccountingScope;
import com.moovpark.moovparkbackend.services.finance.AccountingScopeService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Hoa hồng sales theo tiền đã thu (06/11).
 *
 * <p>Vòng đời một dòng: deal WON tạo {@code ESTIMATED} (giá trị chốt × % gợi ý) → kế toán xác nhận đã thu
 * ({@code COLLECTED}, tính lại trên tiền thu thật) → duyệt ({@code APPROVED}) → đã chi ({@code PAID}). Deal mở lại trước
 * khi duyệt thì dòng thành {@code VOID}; WON lại thì dòng đó được dựng lại từ đầu.</p>
 *
 * <p>WHY tính trên tiền đã thu, không trên giá trị deal: giá trị WON do sales tự nhập (hoặc tổng báo giá), khách có thể
 * chưa trả hay trả ít hơn. Kế toán là người duy nhất thấy hoá đơn đã thanh toán nên họ xác nhận con số cuối.</p>
 *
 * <p>WHY JDBC thay vì entity: mọi thao tác đổi tiền khoá dòng bằng {@code SELECT ... FOR UPDATE} rồi ghi có điều kiện
 * theo trạng thái. Hai kế toán bấm "Duyệt" và "Sửa %" cùng lúc thì người sau thấy trạng thái mới, không ghi đè số đã duyệt.
 * Danh sách cũng cần join tên trung tâm và tên sales trong một câu.</p>
 *
 * <p>Ai thấy gì: admin thấy hết; kế toán thấy các nước trong vùng kế toán ({@link AccountingScopeService}); sales thấy
 * dòng của mình, giám đốc nước thấy thêm dòng của nước mình quản. Chỉ admin và kế toán được thao tác.</p>
 */
@Service
public class CrmCommissionService {

    public static final String ESTIMATED = "ESTIMATED";
    public static final String COLLECTED = "COLLECTED";
    public static final String APPROVED = "APPROVED";
    public static final String PAID = "PAID";
    public static final String VOID = "VOID";
    private static final Set<String> STATUSES = Set.of(ESTIMATED, COLLECTED, APPROVED, PAID, VOID);
    private static final Set<String> KINDS = Set.of("NEW", "RENEWAL");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int EXPORT_LIMIT = 5000;

    static final String AUDIT_COLLECTED = "COMMISSION_COLLECTED";
    static final String AUDIT_PERCENT = "COMMISSION_PERCENT";
    static final String AUDIT_APPROVED = "COMMISSION_APPROVED";
    static final String AUDIT_PAID = "COMMISSION_PAID";
    static final String AUDIT_POLICY = "COMMISSION_POLICY";
    static final String NOTIFY_PAID = "COMMISSION_PAID";

    // ───────────────────────── dữ liệu vào / ra ─────────────────────────

    public record Filter(String status, String country, Integer ownerId, LocalDate from, LocalDate to) {
    }

    public record Row(Integer id, Integer dealId, Integer accountId, String accountName, Integer ownerUserId, String ownerName,
                      String country, String currency, String dealKind, BigDecimal wonValue, LocalDateTime wonAt,
                      String status, BigDecimal suggestedPct, BigDecimal finalPct, String pctReason,
                      BigDecimal collectedAmount, String collectedNote, LocalDateTime collectedAt,
                      BigDecimal commissionAmount, LocalDateTime approvedAt, LocalDateTime paidAt, String paidRef,
                      int invoiceCount) {
    }

    public record PageResult(List<Row> items, long total, int page, int size) {
    }

    /** Tổng theo tiền tệ (VND và USD không cộng lẫn, quyết định 12 của plan). */
    public record Totals(String currency, BigDecimal wonValue, BigDecimal collected, BigDecimal estimated,
                         BigDecimal awaitingApproval, BigDecimal approved, BigDecimal paid, long deals) {
    }

    public record InvoiceCandidate(Integer invoiceId, String orderId, BigDecimal amount, String currency,
                                   LocalDateTime paidAt, boolean linkedHere) {
    }

    /** {@code invoiceIds} khác rỗng: tính theo hoá đơn. Rỗng: nhập tay {@code amount} kèm {@code note} bắt buộc. */
    public record Collect(List<Integer> invoiceIds, BigDecimal amount, String note) {
    }

    public record ChangePercent(BigDecimal percent, String reason) {
    }

    public record Pay(String paidRef) {
    }

    public record Policy(Integer id, String country, Integer userId, String userName, String dealKind, BigDecimal percent,
                         LocalDate effectiveFrom) {
    }

    public record PolicyInput(String country, Integer userId, String dealKind, BigDecimal percent, LocalDate effectiveFrom) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final CrmScopeService scopeService;
    private final AccountingScopeService accountingScope;
    private final CrmAuditService auditService;
    private final CrmNotificationService notificationService;
    private final boolean enabled;

    public CrmCommissionService(NamedParameterJdbcTemplate jdbc, CrmScopeService scopeService,
                                AccountingScopeService accountingScope, CrmAuditService auditService,
                                CrmNotificationService notificationService,
                                @Value("${app.crm.commission.enabled:false}") boolean enabled) {
        this.jdbc = jdbc;
        this.scopeService = scopeService;
        this.accountingScope = accountingScope;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.enabled = enabled;
    }

    public boolean enabled() {
        return enabled;
    }

    // ───────────────────────── móc từ CrmDealService (cùng transaction với đổi giai đoạn) ─────────────────────────

    /**
     * Deal vừa sang WON: chụp giá trị chốt lên deal (luôn làm, kể cả khi tắt hoa hồng, vì báo cáo đọc cột này) và tạo dòng
     * hoa hồng dự kiến. Dòng VOID cũ của cùng deal (deal từng WON rồi mở lại) được dựng lại từ đầu.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void onWon(Integer dealId) {
        jdbc.update("UPDATE crm_deals SET won_value = value WHERE id = :id AND stage = 'WON'", Map.of("id", dealId));
        if (!enabled) return;
        Map<String, Object> deal = jdbc.queryForMap("""
                SELECT owner_user_id, country, currency, deal_kind, value, closed_at FROM crm_deals WHERE id = :id
                """, Map.of("id", dealId));
        String country = (String) deal.get("country");
        Integer owner = (Integer) deal.get("owner_user_id");
        String kind = (String) deal.get("deal_kind");
        BigDecimal value = (BigDecimal) deal.get("value");
        LocalDateTime wonAt = deal.get("closed_at") == null ? LocalDateTime.now() : ((Timestamp) deal.get("closed_at")).toLocalDateTime();
        BigDecimal pct = suggestedPercent(country, owner, kind, wonAt.toLocalDate());
        String currency = (String) deal.get("currency");
        var params = new MapSqlParameterSource().addValue("deal", dealId).addValue("owner", owner).addValue("country", country)
                .addValue("currency", currency).addValue("kind", kind).addValue("value", value)
                .addValue("wonAt", Timestamp.valueOf(wonAt)).addValue("pct", pct)
                .addValue("amount", money(value.multiply(pct).divide(HUNDRED), currency));
        // Chỉ ghi đè dòng VOID: dòng còn sống (không nên có, vì deal WON không WON lần hai) giữ nguyên số kế toán đã làm.
        jdbc.update("""
                INSERT INTO crm_commissions (deal_id, owner_user_id, country, currency, deal_kind, won_value, won_at,
                                             suggested_pct, final_pct, commission_amount)
                VALUES (:deal, :owner, :country, :currency, :kind, :value, :wonAt, :pct, :pct, :amount)
                ON CONFLICT (deal_id) DO UPDATE SET
                    owner_user_id = EXCLUDED.owner_user_id, country = EXCLUDED.country, currency = EXCLUDED.currency,
                    deal_kind = EXCLUDED.deal_kind, won_value = EXCLUDED.won_value, won_at = EXCLUDED.won_at,
                    status = 'ESTIMATED', suggested_pct = EXCLUDED.suggested_pct, final_pct = EXCLUDED.final_pct,
                    pct_reason = NULL, collected_amount = NULL, collected_note = NULL, collected_by = NULL,
                    collected_at = NULL, commission_amount = EXCLUDED.commission_amount, approved_by = NULL,
                    approved_at = NULL, paid_by = NULL, paid_at = NULL, paid_ref = NULL, updated_at = now()
                WHERE crm_commissions.status = 'VOID'
                """, params);
    }

    /**
     * Deal rời WON. Hoa hồng đã duyệt hoặc đã chi thì chặn (409): tiền đã qua kế toán không được biến mất vì sales kéo thẻ.
     * Chưa duyệt thì VOID và gỡ hoá đơn đã gắn để hoá đơn đó dùng được cho deal khác. Chạy cả khi tắt cờ: dòng tạo lúc cờ
     * còn bật vẫn phải được xử lý đúng.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void onReopened(Integer dealId) {
        String status = lockStatusByDeal(dealId);
        if (APPROVED.equals(status) || PAID.equals(status)) {
            throw new ConflictException("CRM_COMMISSION_LOCKED",
                    "Hoa hồng của deal này đã được duyệt hoặc đã chi, không mở lại deal được. Liên hệ kế toán");
        }
        jdbc.update("UPDATE crm_deals SET won_value = NULL WHERE id = :id", Map.of("id", dealId));
        if (status == null || VOID.equals(status)) return;
        jdbc.update("""
                DELETE FROM crm_commission_invoices
                WHERE commission_id = (SELECT id FROM crm_commissions WHERE deal_id = :id)
                """, Map.of("id", dealId));
        jdbc.update("UPDATE crm_commissions SET status = 'VOID', updated_at = now() WHERE deal_id = :id", Map.of("id", dealId));
    }

    /**
     * Sửa giá trị của deal đã WON. {@code crm_deals.won_value} là ảnh chụp lúc chốt và KHÔNG đổi theo lần sửa này: báo cáo
     * "doanh thu chốt" của kỳ đã báo cáo không được trôi vì một lần sửa sau đó. Hoa hồng dự kiến cũng giữ theo giá trị chốt
     * (kế toán sẽ tính lại trên số tiền thu thật). Việc duy nhất ở đây là chặn: kế toán đã xác nhận thu thì không sửa nữa.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireValueEditable(Integer dealId) {
        String status = lockStatusByDeal(dealId);
        if (valueLocked(status)) {
            throw new ConflictException("CRM_COMMISSION_LOCKED",
                    "Kế toán đã xác nhận tiền thu của deal này, không đổi giá trị chốt được nữa");
        }
    }

    /**
     * Giá trị deal đã bị khoá chưa (hoa hồng đã xác nhận thu/duyệt/chi). Chỉ đọc, không khoá dòng: dùng để NÉ việc sửa chứ không
     * để chặn, ví dụ khách nhận báo giá trên deal đã WON thì vẫn chấp nhận được mà không đụng giá trị.
     */
    @Transactional(readOnly = true)
    public boolean isValueLocked(Integer dealId) {
        List<String> rows = jdbc.queryForList("SELECT status FROM crm_commissions WHERE deal_id = :id", Map.of("id", dealId), String.class);
        return !rows.isEmpty() && valueLocked(rows.get(0));
    }

    private static boolean valueLocked(String status) {
        return status != null && !ESTIMATED.equals(status) && !VOID.equals(status);
    }

    /** Trạng thái hoa hồng của deal (null khi chưa có), khoá dòng tới hết transaction. */
    private String lockStatusByDeal(Integer dealId) {
        List<String> rows = jdbc.queryForList("SELECT status FROM crm_commissions WHERE deal_id = :id FOR UPDATE",
                Map.of("id", dealId), String.class);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * % gợi ý: dòng cụ thể nhất (sales + nước, rồi sales, rồi nước, rồi toàn cầu), hiệu lực gần nhất không sau ngày chốt.
     * Không có dòng nào thì 0%: kế toán thấy 0 và tự đặt, thay vì hệ thống đoán một con số.
     */
    BigDecimal suggestedPercent(String country, Integer ownerId, String kind, LocalDate on) {
        var params = new MapSqlParameterSource().addValue("country", country).addValue("owner", ownerId)
                .addValue("kind", kind).addValue("on", on);
        List<BigDecimal> rows = jdbc.queryForList("""
                SELECT percent FROM crm_commission_policies
                WHERE deal_kind = :kind AND effective_from <= :on
                  AND (country IS NULL OR country = :country)
                  AND (user_id IS NULL OR user_id = CAST(:owner AS INTEGER))
                ORDER BY (user_id IS NOT NULL) DESC, (country IS NOT NULL) DESC, effective_from DESC
                LIMIT 1
                """, params, BigDecimal.class);
        return rows.isEmpty() ? BigDecimal.ZERO : rows.get(0);
    }

    // ───────────────────────── xem ─────────────────────────

    @Transactional(readOnly = true)
    public PageResult list(User viewer, Filter filter, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        var params = new MapSqlParameterSource();
        String where = where(viewer, filter, params);
        Long total = jdbc.queryForObject("SELECT count(*) FROM crm_commissions c " + where, params, Long.class);
        params.addValue("limit", safeSize).addValue("offset", safePage * safeSize);
        List<Row> items = jdbc.query(SELECT_ROWS + where + " ORDER BY c.won_at DESC, c.id DESC LIMIT :limit OFFSET :offset",
                params, this::row);
        return new PageResult(items, total == null ? 0 : total, safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public List<Totals> totals(User viewer, Filter filter) {
        var params = new MapSqlParameterSource();
        String where = where(viewer, filter, params);
        // VOID không vào tổng (deal đã mở lại). Ô "chờ duyệt" là tiền đã thu nhưng chưa duyệt.
        return jdbc.query("""
                SELECT c.currency,
                       COALESCE(SUM(c.won_value) FILTER (WHERE c.status <> 'VOID'), 0) AS won_value,
                       COALESCE(SUM(c.collected_amount) FILTER (WHERE c.status <> 'VOID'), 0) AS collected,
                       COALESCE(SUM(c.commission_amount) FILTER (WHERE c.status = 'ESTIMATED'), 0) AS estimated,
                       COALESCE(SUM(c.commission_amount) FILTER (WHERE c.status = 'COLLECTED'), 0) AS awaiting,
                       COALESCE(SUM(c.commission_amount) FILTER (WHERE c.status = 'APPROVED'), 0) AS approved,
                       COALESCE(SUM(c.commission_amount) FILTER (WHERE c.status = 'PAID'), 0) AS paid,
                       count(*) FILTER (WHERE c.status <> 'VOID') AS deals
                FROM crm_commissions c
                """ + where + " GROUP BY c.currency ORDER BY c.currency", params,
                (rs, i) -> new Totals(rs.getString("currency"), rs.getBigDecimal("won_value"), rs.getBigDecimal("collected"),
                        rs.getBigDecimal("estimated"), rs.getBigDecimal("awaiting"), rs.getBigDecimal("approved"),
                        rs.getBigDecimal("paid"), rs.getLong("deals")));
    }

    /** Tổng theo từng sales và loại tiền (màn Đội của tôi). Cùng phạm vi người xem như danh sách. */
    public record OwnerTotals(Integer ownerId, String currency, BigDecimal collected, BigDecimal estimated,
                              BigDecimal awaitingApproval, BigDecimal approved, BigDecimal paid) {
    }

    @Transactional(readOnly = true)
    public List<OwnerTotals> totalsByOwner(User viewer, Filter filter) {
        var params = new MapSqlParameterSource();
        String where = where(viewer, filter, params) + " AND c.owner_user_id IS NOT NULL";
        return jdbc.query("""
                SELECT c.owner_user_id, c.currency,
                       COALESCE(SUM(c.collected_amount), 0) AS collected,
                       COALESCE(SUM(c.commission_amount) FILTER (WHERE c.status = 'ESTIMATED'), 0) AS estimated,
                       COALESCE(SUM(c.commission_amount) FILTER (WHERE c.status = 'COLLECTED'), 0) AS awaiting,
                       COALESCE(SUM(c.commission_amount) FILTER (WHERE c.status = 'APPROVED'), 0) AS approved,
                       COALESCE(SUM(c.commission_amount) FILTER (WHERE c.status = 'PAID'), 0) AS paid
                FROM crm_commissions c
                """ + where + " GROUP BY c.owner_user_id, c.currency", params,
                (rs, i) -> new OwnerTotals(rs.getInt("owner_user_id"), rs.getString("currency"), rs.getBigDecimal("collected"),
                        rs.getBigDecimal("estimated"), rs.getBigDecimal("awaiting"), rs.getBigDecimal("approved"),
                        rs.getBigDecimal("paid")));
    }

    @Transactional(readOnly = true)
    public Row get(User viewer, Integer id) {
        return visibleRow(viewer, id);
    }

    /**
     * Hoá đơn đã thanh toán của trung tâm (partner nối với account của deal), mới nhất trước. Hoá đơn đã gắn cho deal khác
     * không hiện. Số tiền đổi về đơn vị của deal: hoá đơn USD lưu theo cent nên chia 100.
     */
    @Transactional(readOnly = true)
    public List<InvoiceCandidate> invoiceCandidates(User actor, Integer id) {
        Row row = requireManageable(actor, id);
        var params = new MapSqlParameterSource().addValue("account", row.accountId()).addValue("commission", id);
        List<InvoiceCandidate> out = new ArrayList<>();
        jdbc.query("""
                SELECT i.id, i.order_id, i.total_amount, i.currency, i.display_amount, i.display_currency, i.payment_date,
                       (l.commission_id IS NOT NULL) AS linked_here
                FROM invoice_subscriptions i
                JOIN crm_accounts a ON a.partner_id = i.partner_id AND a.id = :account
                LEFT JOIN crm_commission_invoices l ON l.invoice_id = i.id
                WHERE i.payment_status = 'PAID' AND (l.commission_id IS NULL OR l.commission_id = :commission)
                ORDER BY i.payment_date DESC NULLS LAST, i.id DESC
                LIMIT 50
                """, params, rs -> {
            BigDecimal amount = invoiceAmount(rs, row.currency());
            out.add(new InvoiceCandidate(rs.getInt("id"), rs.getString("order_id"), amount,
                    amount == null ? rs.getString("currency") : row.currency(), toLocal(rs.getTimestamp("payment_date")),
                    rs.getBoolean("linked_here")));
        });
        return out;
    }

    // ───────────────────────── thao tác của kế toán ─────────────────────────

    @Transactional
    public Row collect(User actor, Integer id, Collect request) {
        Row row = lockedManageable(actor, id);
        String status = row.status();
        requireStatus(status, Set.of(ESTIMATED, COLLECTED), "Chỉ xác nhận thu khi hoa hồng còn dự kiến hoặc chưa duyệt");
        List<Integer> invoiceIds = request.invoiceIds() == null ? List.of()
                : request.invoiceIds().stream().filter(java.util.Objects::nonNull).distinct().toList();
        String note = trimToNull(request.note(), 300, "Ghi chú");
        BigDecimal collected;
        jdbc.update("DELETE FROM crm_commission_invoices WHERE commission_id = :id", Map.of("id", id));
        if (!invoiceIds.isEmpty()) {
            collected = BigDecimal.ZERO;
            for (Integer invoiceId : invoiceIds) {
                collected = collected.add(linkInvoice(row, invoiceId));
            }
        } else {
            if (request.amount() == null || request.amount().signum() <= 0) {
                throw new BusinessException("CRM_COMMISSION_AMOUNT_REQUIRED", "Chọn hoá đơn đã thu hoặc nhập số tiền đã thu lớn hơn 0");
            }
            if (note == null) {
                throw new BusinessException("CRM_COMMISSION_NOTE_REQUIRED", "Nhập tay số đã thu phải kèm ghi chú (số chứng từ, ngày nhận)");
            }
            collected = money(request.amount(), row.currency());
        }
        BigDecimal amount = money(collected.multiply(row.finalPct()).divide(HUNDRED), row.currency());
        jdbc.update("""
                UPDATE crm_commissions SET status = 'COLLECTED', collected_amount = :collected, collected_note = :note,
                    collected_by = :actor, collected_at = now(), commission_amount = :amount, updated_at = now()
                WHERE id = :id
                """, new MapSqlParameterSource().addValue("collected", collected).addValue("note", note)
                .addValue("actor", actor.getId()).addValue("amount", amount).addValue("id", id));
        audit(AUDIT_COLLECTED, actor, row, Map.of("collected", collected, "invoices", invoiceIds, "commission", amount));
        return visibleRow(actor, id);
    }

    @Transactional
    public Row changePercent(User actor, Integer id, ChangePercent request) {
        Row row = lockedManageable(actor, id);
        String status = row.status();
        requireStatus(status, Set.of(ESTIMATED, COLLECTED), "Chỉ sửa % khi hoa hồng chưa duyệt");
        BigDecimal pct = percent(request.percent());
        String reason = trimToNull(request.reason(), 300, "Lý do");
        if (reason == null) {
            throw new BusinessException("CRM_COMMISSION_REASON_REQUIRED", "Sửa % hoa hồng phải ghi lý do");
        }
        BigDecimal base = COLLECTED.equals(status) ? row.collectedAmount() : row.wonValue();
        BigDecimal amount = money(base.multiply(pct).divide(HUNDRED), row.currency());
        jdbc.update("""
                UPDATE crm_commissions SET final_pct = :pct, pct_reason = :reason, commission_amount = :amount, updated_at = now()
                WHERE id = :id
                """, new MapSqlParameterSource().addValue("pct", pct).addValue("reason", reason)
                .addValue("amount", amount).addValue("id", id));
        audit(AUDIT_PERCENT, actor, row, Map.of("from", row.finalPct(), "to", pct, "reason", reason));
        return visibleRow(actor, id);
    }

    @Transactional
    public Row approve(User actor, Integer id) {
        Row row = lockedManageable(actor, id);
        requireStatus(row.status(), Set.of(COLLECTED), "Chỉ duyệt hoa hồng đã xác nhận tiền thu");
        if (actor.getId().equals(row.ownerUserId())) {
            throw new ForbiddenException("Không được tự duyệt hoa hồng của chính mình");
        }
        jdbc.update("UPDATE crm_commissions SET status = 'APPROVED', approved_by = :actor, approved_at = now(), updated_at = now() WHERE id = :id",
                Map.of("actor", actor.getId(), "id", id));
        audit(AUDIT_APPROVED, actor, row, Map.of("commission", row.commissionAmount()));
        return visibleRow(actor, id);
    }

    @Transactional
    public Row pay(User actor, Integer id, Pay request) {
        Row row = lockedManageable(actor, id);
        requireStatus(row.status(), Set.of(APPROVED), "Chỉ đánh dấu đã chi cho hoa hồng đã duyệt");
        String ref = trimToNull(request.paidRef(), 100, "Số chứng từ");
        if (ref == null) {
            throw new BusinessException("CRM_COMMISSION_PAID_REF_REQUIRED", "Nhập số phiếu chi hoặc mã giao dịch");
        }
        jdbc.update("UPDATE crm_commissions SET status = 'PAID', paid_by = :actor, paid_at = now(), paid_ref = :ref, updated_at = now() WHERE id = :id",
                Map.of("actor", actor.getId(), "ref", ref, "id", id));
        audit(AUDIT_PAID, actor, row, Map.of("commission", row.commissionAmount(), "paidRef", ref));
        if (row.ownerUserId() != null) {
            notificationService.notify(row.ownerUserId(), NOTIFY_PAID, null,
                    Map.of("dealId", row.dealId(), "accountName", row.accountName() == null ? "" : row.accountName(),
                            "amount", row.commissionAmount(), "currency", row.currency()),
                    "commission-paid:" + id);
        }
        return visibleRow(actor, id);
    }

    // ───────────────────────── bảng % (admin) ─────────────────────────

    @Transactional(readOnly = true)
    public List<Policy> policies() {
        return jdbc.query("""
                SELECT p.id, p.country, p.user_id, u.full_name, p.deal_kind, p.percent, p.effective_from
                FROM crm_commission_policies p LEFT JOIN users u ON u.id = p.user_id
                ORDER BY p.country NULLS FIRST, u.full_name NULLS FIRST, p.deal_kind, p.effective_from DESC
                """, Map.of(), (rs, i) -> new Policy(rs.getInt("id"), rs.getString("country"),
                (Integer) rs.getObject("user_id"), rs.getString("full_name"), rs.getString("deal_kind"),
                rs.getBigDecimal("percent"), rs.getDate("effective_from").toLocalDate()));
    }

    /** Thêm một mức % (hoặc sửa mức có cùng nước/sales/loại/ngày hiệu lực). Không sửa ngày cũ để deal đã chốt giữ % cũ. */
    @Transactional
    public Policy savePolicy(User admin, PolicyInput input) {
        String country = input.country() == null || input.country().isBlank() ? null : input.country().trim().toUpperCase(Locale.ROOT);
        if (country != null && !Set.of(Locale.getISOCountries()).contains(country)) {
            throw new BusinessException("CRM_COUNTRY_INVALID", "Mã nước phải là ISO 3166-1 alpha-2, ví dụ VN");
        }
        String kind = input.dealKind() == null ? "" : input.dealKind().trim().toUpperCase(Locale.ROOT);
        if (!KINDS.contains(kind)) {
            throw new BusinessException("CRM_DEAL_KIND_INVALID", "Loại deal phải là NEW hoặc RENEWAL");
        }
        BigDecimal pct = percent(input.percent());
        LocalDate from = input.effectiveFrom() == null ? LocalDate.now() : input.effectiveFrom();
        var params = new MapSqlParameterSource().addValue("country", country).addValue("user", input.userId())
                .addValue("kind", kind).addValue("pct", pct).addValue("from", from).addValue("by", admin.getId());
        Integer id = jdbc.queryForObject("""
                INSERT INTO crm_commission_policies (country, user_id, deal_kind, percent, effective_from, created_by)
                VALUES (:country, :user, :kind, :pct, :from, :by)
                ON CONFLICT (COALESCE(country, ''), COALESCE(user_id, 0), deal_kind, effective_from)
                DO UPDATE SET percent = EXCLUDED.percent, created_by = EXCLUDED.created_by
                RETURNING id
                """, params, Integer.class);
        auditService.record(AUDIT_POLICY, admin.getId(), null, null,
                mapOf("policyId", id, "country", country, "userId", input.userId(), "kind", kind, "percent", pct, "from", from.toString()));
        return policies().stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public void deletePolicy(User admin, Integer id) {
        if (jdbc.update("DELETE FROM crm_commission_policies WHERE id = :id", Map.of("id", id)) == 0) {
            throw new ResourceNotFoundException("Không tìm thấy mức % " + id);
        }
        auditService.record(AUDIT_POLICY, admin.getId(), null, null, Map.of("deletedPolicyId", id));
    }

    // ───────────────────────── CSV cho kế toán ─────────────────────────

    @Transactional(readOnly = true)
    public String exportCsv(User viewer, Filter filter) {
        var params = new MapSqlParameterSource();
        String where = where(viewer, filter, params);
        params.addValue("limit", EXPORT_LIMIT);
        List<Row> rows = jdbc.query(SELECT_ROWS + where + " ORDER BY c.won_at DESC, c.id DESC LIMIT :limit", params, this::row);
        StringBuilder sb = new StringBuilder("﻿"); // BOM để Excel đọc đúng ký tự có dấu trong tên trung tâm/sales; tên cột dùng tiếng Anh cho nhân viên nước ngoài
        sb.append("id,deal_id,center,sales,country,deal_kind,currency,won_value,won_date,collected,suggested_pct,final_pct,pct_reason,commission,status,approved_date,paid_date,payment_ref\n");
        for (Row r : rows) {
            sb.append(r.id()).append(',').append(r.dealId()).append(',').append(csv(r.accountName())).append(',')
                    .append(csv(r.ownerName())).append(',').append(r.country()).append(',').append(r.dealKind()).append(',')
                    .append(r.currency()).append(',').append(plain(r.wonValue())).append(',').append(r.wonAt().toLocalDate()).append(',')
                    .append(plain(r.collectedAmount())).append(',').append(plain(r.suggestedPct())).append(',')
                    .append(plain(r.finalPct())).append(',').append(csv(r.pctReason())).append(',')
                    .append(plain(r.commissionAmount())).append(',').append(r.status()).append(',')
                    .append(r.approvedAt() == null ? "" : r.approvedAt().toLocalDate()).append(',')
                    .append(r.paidAt() == null ? "" : r.paidAt().toLocalDate()).append(',').append(csv(r.paidRef())).append('\n');
        }
        return sb.toString();
    }

    // ───────────────────────── phạm vi ─────────────────────────

    private static final String SELECT_ROWS = """
            SELECT c.*, d.account_id, a.name AS account_name, u.full_name AS owner_name,
                   (SELECT count(*) FROM crm_commission_invoices l WHERE l.commission_id = c.id) AS invoice_count
            FROM crm_commissions c
            JOIN crm_deals d ON d.id = c.deal_id
            LEFT JOIN crm_accounts a ON a.id = d.account_id
            LEFT JOIN users u ON u.id = c.owner_user_id
            """;

    /**
     * Điều kiện "người này được thấy dòng nào" cộng bộ lọc. Người có nhiều vai được hợp quyền của các vai. Bộ lọc nước chỉ
     * thu hẹp, không bao giờ mở rộng (cộng thêm AND).
     */
    private String where(User viewer, Filter filter, MapSqlParameterSource params) {
        List<String> and = new ArrayList<>();
        and.add(visibility(viewer, params));
        if (filter != null) {
            if (filter.status() != null && !filter.status().isBlank()) {
                String st = filter.status().trim().toUpperCase(Locale.ROOT);
                if (!STATUSES.contains(st)) throw new BusinessException("CRM_COMMISSION_STATUS_INVALID", "Trạng thái không hợp lệ");
                and.add("c.status = :fStatus");
                params.addValue("fStatus", st);
            } else {
                and.add("c.status <> 'VOID'");
            }
            if (filter.country() != null && !filter.country().isBlank()) {
                and.add("c.country = :fCountry");
                params.addValue("fCountry", filter.country().trim().toUpperCase(Locale.ROOT));
            }
            if (filter.ownerId() != null) {
                and.add("c.owner_user_id = :fOwner");
                params.addValue("fOwner", filter.ownerId());
            }
            if (filter.from() != null) {
                and.add("c.won_at >= :fFrom");
                params.addValue("fFrom", Timestamp.valueOf(filter.from().atStartOfDay()));
            }
            if (filter.to() != null) {
                and.add("c.won_at < :fTo");
                params.addValue("fTo", Timestamp.valueOf(filter.to().plusDays(1).atStartOfDay()));
            }
        }
        return "WHERE " + String.join(" AND ", and);
    }

    private String visibility(User viewer, MapSqlParameterSource params) {
        if (has(viewer, UserRole.SYSTEM_ADMIN)) return "TRUE";
        List<String> or = new ArrayList<>();
        if (has(viewer, UserRole.SYSTEM_ACCOUNTANT)) {
            AccountingScope scope = accountingScope.of(viewer);
            if (!scope.restricted()) return "TRUE";
            if (!scope.countries().isEmpty()) {
                or.add("c.country IN (:accCountries)");
                params.addValue("accCountries", scope.countries());
            }
        }
        if (has(viewer, UserRole.SYSTEM_SALES)) {
            or.add("c.owner_user_id = :viewerId");
            params.addValue("viewerId", viewer.getId());
            Set<String> managed = scopeService.of(viewer).managerCountries();
            if (!managed.isEmpty()) {
                or.add("c.country IN (:mgrCountries)");
                params.addValue("mgrCountries", managed);
            }
        }
        return or.isEmpty() ? "FALSE" : "(" + String.join(" OR ", or) + ")";
    }

    /** Dòng người này thấy được; ngoài phạm vi trả 404 như mọi route có id (không lộ là dòng có tồn tại). */
    private Row visibleRow(User viewer, Integer id) {
        var params = new MapSqlParameterSource().addValue("id", id);
        String where = "WHERE c.id = :id AND " + visibility(viewer, params);
        List<Row> rows = jdbc.query(SELECT_ROWS + where, params, this::row);
        if (rows.isEmpty()) throw new ResourceNotFoundException("Không tìm thấy hoa hồng " + id);
        return rows.get(0);
    }

    /** Thao tác tiền: chỉ admin, hoặc kế toán có nước của dòng trong vùng. Giám đốc sales chỉ xem. */
    private Row requireManageable(User actor, Integer id) {
        Row row = visibleRow(actor, id);
        boolean admin = has(actor, UserRole.SYSTEM_ADMIN);
        boolean accountant = has(actor, UserRole.SYSTEM_ACCOUNTANT) && accountingScope.of(actor).allows(row.country());
        if (!admin && !accountant) {
            throw new ForbiddenException("Chỉ kế toán hoặc admin được xử lý hoa hồng");
        }
        return row;
    }

    /**
     * Kiểm quyền, KHOÁ dòng, rồi đọc lại dòng. Thứ tự này là chủ ý: đọc trước khi khoá thì số liệu có thể đã cũ khi người kia
     * commit xong (tính hoa hồng bằng % cũ, hoặc NPE vì {@code collectedAmount} vừa được điền). Đọc lại SAU khi giữ khoá luôn
     * thấy bản mới nhất đã commit (READ COMMITTED), và không ai chen được cho tới hết transaction.
     */
    private Row lockedManageable(User actor, Integer id) {
        requireManageable(actor, id);
        lockStatus(id);
        return visibleRow(actor, id);
    }

    private String lockStatus(Integer id) {
        return jdbc.queryForObject("SELECT status FROM crm_commissions WHERE id = :id FOR UPDATE", Map.of("id", id), String.class);
    }

    private static void requireStatus(String status, Set<String> allowed, String message) {
        if (!allowed.contains(status)) throw new ConflictException("CRM_COMMISSION_STATUS", message + " (hiện tại: " + status + ")");
    }

    /**
     * Gắn một hoá đơn vào hoa hồng và trả số tiền theo đơn vị của deal. Hoá đơn phải đã thanh toán, thuộc đúng trung tâm
     * của deal và chưa gắn cho deal khác (UNIQUE ở DB chặn cả khi hai kế toán làm cùng lúc).
     */
    private BigDecimal linkInvoice(Row row, Integer invoiceId) {
        var params = new MapSqlParameterSource().addValue("invoice", invoiceId).addValue("account", row.accountId());
        List<BigDecimal> amounts = jdbc.query("""
                SELECT i.total_amount, i.currency, i.display_amount, i.display_currency
                FROM invoice_subscriptions i JOIN crm_accounts a ON a.partner_id = i.partner_id AND a.id = :account
                WHERE i.id = :invoice AND i.payment_status = 'PAID'
                """, params, (rs, n) -> {
            BigDecimal amount = invoiceAmount(rs, row.currency());
            if (amount == null) {
                throw new BusinessException("CRM_COMMISSION_CURRENCY_MISMATCH",
                        "Hoá đơn " + invoiceId + " không có số tiền bằng " + row.currency() + ", hãy nhập tay số đã thu");
            }
            return amount;
        });
        if (amounts.isEmpty()) {
            throw new BusinessException("CRM_COMMISSION_INVOICE_INVALID",
                    "Hoá đơn " + invoiceId + " chưa thanh toán hoặc không thuộc trung tâm của deal này");
        }
        int inserted = jdbc.update("""
                INSERT INTO crm_commission_invoices (commission_id, invoice_id, amount) VALUES (:commission, :invoice, :amount)
                ON CONFLICT (invoice_id) DO NOTHING
                """, params.addValue("commission", row.id()).addValue("amount", amounts.get(0)));
        if (inserted == 0) {
            throw new ConflictException("CRM_COMMISSION_INVOICE_USED", "Hoá đơn " + invoiceId + " đã được tính hoa hồng cho deal khác");
        }
        return amounts.get(0);
    }

    /**
     * Số tiền của hoá đơn theo tiền tệ của deal, ở đơn vị chính. {@code total_amount} và {@code display_amount} lưu ở đơn vị
     * nhỏ nhất (USD là cent; VND vốn không có đơn vị nhỏ hơn). Không khớp tiền tệ nào thì null (không tự quy đổi tỷ giá).
     */
    private static BigDecimal invoiceAmount(ResultSet rs, String currency) throws SQLException {
        BigDecimal minor = null;
        if (currency.equalsIgnoreCase(rs.getString("currency"))) minor = rs.getBigDecimal("total_amount");
        else if (currency.equalsIgnoreCase(rs.getString("display_currency"))) minor = rs.getBigDecimal("display_amount");
        if (minor == null) return null;
        return "VND".equalsIgnoreCase(currency) ? minor.setScale(0, RoundingMode.HALF_UP)
                : minor.movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    }

    // ───────────────────────── tiện ích ─────────────────────────

    private Row row(ResultSet rs, int i) throws SQLException {
        return new Row(rs.getInt("id"), rs.getInt("deal_id"), (Integer) rs.getObject("account_id"), rs.getString("account_name"),
                (Integer) rs.getObject("owner_user_id"), rs.getString("owner_name"), rs.getString("country"),
                rs.getString("currency"), rs.getString("deal_kind"), rs.getBigDecimal("won_value"),
                toLocal(rs.getTimestamp("won_at")), rs.getString("status"), rs.getBigDecimal("suggested_pct"),
                rs.getBigDecimal("final_pct"), rs.getString("pct_reason"), rs.getBigDecimal("collected_amount"),
                rs.getString("collected_note"), toLocal(rs.getTimestamp("collected_at")), rs.getBigDecimal("commission_amount"),
                toLocal(rs.getTimestamp("approved_at")), toLocal(rs.getTimestamp("paid_at")), rs.getString("paid_ref"),
                rs.getInt("invoice_count"));
    }

    private void audit(String action, User actor, Row row, Map<String, ?> detail) {
        Map<String, Object> all = new LinkedHashMap<>(detail);
        all.put("commissionId", row.id());
        all.put("dealId", row.dealId());
        auditService.record(action, actor.getId(), null, null, all);
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    /** VND làm tròn tới đồng, USD tới cent. */
    static BigDecimal money(BigDecimal amount, String currency) {
        return amount.setScale("VND".equalsIgnoreCase(currency) ? 0 : 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal percent(BigDecimal value) {
        if (value == null || value.signum() < 0 || value.compareTo(HUNDRED) > 0 || value.stripTrailingZeros().scale() > 2) {
            throw new BusinessException("CRM_COMMISSION_PERCENT_INVALID", "% hoa hồng từ 0 đến 100, tối đa 2 chữ số thập phân");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String trimToNull(String value, int max, String label) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim();
        if (v.length() > max) throw new BusinessException("CRM_COMMISSION_TEXT_TOO_LONG", label + " tối đa " + max + " ký tự");
        return v;
    }

    private static boolean has(User user, UserRole role) {
        return user.getRoles() != null && user.getRoles().contains(role);
    }

    private static LocalDateTime toLocal(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }

    private static String plain(BigDecimal v) {
        return v == null ? "" : v.toPlainString();
    }

    /** Ô CSV: bọc nháy khi có dấu phẩy/nháy/xuống dòng; ô bắt đầu bằng = + - @ thêm nháy đơn để Excel không chạy công thức. */
    private static String csv(String v) {
        if (v == null) return "";
        String s = v;
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
