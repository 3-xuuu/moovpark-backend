package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * RevenueLedger — Sổ cái doanh thu (append-only, immutable).
 * <p>
 * <b>WHY tách thành bảng riêng thay vì query trực tiếp từ Invoice/MoovPassKey:</b>
 * <ul>
 *   <li><b>Audit trail bất biến</b>: Kế toán/legal yêu cầu mỗi dòng tiền có
 *       1 entry không bị UPDATE/DELETE. Cancel registration → ghi reversal
 *       entry âm, KHÔNG sửa entry gốc.</li>
 *   <li><b>Query report O(1) memory</b>: Dashboard Complex/Zone scan 1 bảng
 *       index theo (complex_id, occurred_at) thay vì JOIN Invoice +
 *       MoovPassKey + Partner mỗi lần.</li>
 *   <li><b>Multi-source unification</b>: Học phí + MoovPass + tương lai có
 *       Event ticket, Wallet topup... tất cả vào cùng 1 bảng với enum phân
 *       loại — Complex dashboard hiển thị tổng doanh thu trên 1 query.</li>
 * </ul>
 * <p>
 * <b>Invariant:</b> Mọi setter sau khi persist đều bị cấm về mặt nghiệp vụ.
 * Để sửa: insert 1 entry mới (positive hoặc reversal). Hibernate vẫn cho phép
 * setter (vì JPA), nhưng convention: KHÔNG được gọi setter sau khi save.
 * <p>
 * <b>Naming columns:</b> Theo convention của project — snake_case + dùng
 * SuperBuilder kế thừa BaseEntity (id, createdAt, updatedAt auto-populate).
 */
@Entity
@Table(
        name = "revenue_ledger",
        indexes = {
                @Index(name = "IX_revenue_ledger_complex_time", columnList = "complex_id, occurred_at"),
                @Index(name = "IX_revenue_ledger_zone_time", columnList = "zone_id, occurred_at"),
                @Index(name = "IX_revenue_ledger_source_ref", columnList = "source_type, source_ref_id")
        }
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueLedger extends BaseEntity {

    /**
     * Thời điểm dòng tiền THỰC TẾ phát sinh — KHÔNG dùng createdAt.
     * <p>
     * <b>WHY tách:</b> Có thể ghi ledger trễ (backfill, replay event).
     * Report doanh thu dựa trên occurredAt (khi nào học phí confirm), không
     * phải createdAt (khi nào row được insert vào DB).
     */
    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    /**
     * Partner CHA (Complex/Center) hưởng roll-up doanh thu. Luôn bắt buộc
     * — kể cả entry MoovPass standalone do chính Complex phát hành.
     */
    @Column(name = "complex_id", nullable = false)
    private Integer complexId;

    /**
     * Partner CON (Zone) phát sinh nghiệp vụ trực tiếp. NULL khi entry thuộc
     * doanh thu thuần Complex (vd: MoovPass standalone do Complex root phát
     * hành cho khách walk-in). Khi cancel registration → reversal cũng set
     * cùng zone_id của entry gốc để đối soát.
     */
    @Column(name = "zone_id")
    private Integer zoneId;

    /**
     * L5: node đang GIỮ tiền — chép từ {@code Invoice.custodianNodeId} lúc ghi sổ. Người
     * bán vẫn là zone_id/complex_id; hai cột lệch nhau nghĩa là một node đang giữ hộ tiền
     * của node kia (nền cho đối soát root ↔ chi nhánh, P3). NULL = dữ liệu trước V7.
     */
    @Column(name = "custodian_node_id")
    private Integer custodianNodeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 40)
    private RevenueSourceType sourceType;

    /**
     * ID của entity gốc tuỳ theo {@code sourceType}:
     *  - REGISTRATION_FEE / REGISTRATION_REVERSAL → registration_request_id.
     *  - MOOVPASS_STANDALONE → moov_pass_key_id.
     *  - MOOVPASS_TOPUP → moov_pass_key_id (nhiều dòng / thẻ, mỗi lần nạp 1 dòng).
     *  - GUEST_ORDER → guest_order_id.
     *  - EVENT_TICKET / EVENT_TICKET_REVERSAL → event_registration_id.
     */
    /** Original monetary entry reversed by this refund; cumulative cap across exits/transfers. */
    @Column(name = "reverses_entry_id")
    private Integer reversesEntryId;

    @Column(name = "source_ref_id", nullable = false)
    private Integer sourceRefId;

    /**
     * Số tiền gross (chưa trừ commission). Có thể ÂM cho reversal entry.
     * BigDecimal(18,2) chuẩn cho tiền tệ — không bao giờ dùng double.
     */
    @Column(name = "gross_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal grossAmount;

    /** Actual new money or verified payout; NULL means legacy cash evidence has not been classified. */
    @Column(name = "cash_movement_amount", precision = 18, scale = 2)
    private BigDecimal cashMovementAmount;

    /** Currency from transaction evidence; NULL means unknown legacy/source currency. */
    @Column(name = "currency_code", length = 3)
    private String currencyCode;

    /**
     * % commission Complex ăn (0.0000 - 1.0000). Hiện tại = 0 (chưa áp dụng
     * commission model). Giữ field để tránh migrate schema khi bật commission.
     */
    @Column(name = "commission_rate", precision = 5, scale = 4)
    @Builder.Default
    private BigDecimal commissionRate = BigDecimal.ZERO;

    /**
     * Phần Zone giữ = gross * (1 - commission_rate). Pre-computed snapshot.
     * <p>
     * <b>WHY pre-compute?</b> Commission rate có thể đổi theo thời gian.
     * Báo cáo lịch sử phải dùng rate tại thời điểm phát sinh, không phải
     * rate hiện hành — snapshot tại insert là cách duy nhất đúng.
     */
    @Column(name = "zone_net", nullable = false, precision = 18, scale = 2)
    private BigDecimal zoneNet;

    /**
     * Phần Complex giữ = gross * commission_rate (cho REGISTRATION_FEE),
     * hoặc = gross (cho MOOVPASS_STANDALONE — 100% về Complex).
     */
    @Column(name = "complex_net", nullable = false, precision = 18, scale = 2)
    private BigDecimal complexNet;

    /** Ghi chú tự do — VD: "Reversal of ledger #123 due to student withdrawal". */
    @Column(name = "note", length = 500)
    private String note;
}
