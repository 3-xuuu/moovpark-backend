package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.dto.response.SettlementResponses.SettlementDirection;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Một kỳ đối soát nội bộ root ↔ chi nhánh ĐÃ CHỐT (P3, docs/ROLE_FUNCTION_MAP.md §9.7).
 *
 * <p><b>Không có dòng = kỳ còn mở:</b> số của kỳ mở được tính trực tiếp từ
 * {@code revenue_ledger} mỗi lần xem, vì doanh thu trong tháng còn phát sinh. Chốt kỳ mới
 * sinh dòng ở đây và đóng băng số — từ đó hai bên chuyển tiền theo đúng con số này, không
 * theo con số "tính lại hôm nay". Xem migration V9 cho lý do không tạo dòng DRAFT lúc xem.</p>
 */
@Entity
@Table(name = "branch_settlement_periods")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BranchSettlementPeriod {

    /** Chỉ hai trạng thái có dòng trong DB; trạng thái thứ ba (OPEN) là "chưa có dòng". */
    public enum Status { CLOSED, SETTLED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Root của cây — lọc theo đây khi root mở bảng đối soát một kỳ. */
    @Column(name = "root_id", nullable = false)
    private Integer rootId;

    @Column(name = "branch_id", nullable = false)
    private Integer branchId;

    /** 'YYYY-MM'. Cùng đơn vị kỳ với royalty MoovPark ↔ root. */
    @Column(name = "period", nullable = false, length = 7)
    private String period;

    @Column(name = "seller_gross", nullable = false, precision = 18, scale = 2)
    @Builder.Default
    private BigDecimal sellerGross = BigDecimal.ZERO;

    @Column(name = "commission", nullable = false, precision = 18, scale = 2)
    @Builder.Default
    private BigDecimal commission = BigDecimal.ZERO;

    @Column(name = "held_by_root", nullable = false, precision = 18, scale = 2)
    @Builder.Default
    private BigDecimal heldByRoot = BigDecimal.ZERO;

    /** NULL for periods closed before the C12 cash snapshot; never backfill from seller gross. */
    @Column(name = "collected_cash", precision = 18, scale = 2)
    private BigDecimal collectedCash;

    @Column(name = "held_by_branch_cash", precision = 18, scale = 2)
    private BigDecimal heldByBranchCash;

    /** Cash-era root custody; null for periods closed before V125. */
    @Column(name = "held_by_root_cash", precision = 18, scale = 2)
    private BigDecimal heldByRootCash;

    @Column(name = "unknown_custody_cash", precision = 18, scale = 2)
    private BigDecimal unknownCustodyCash;

    /** {@code heldByRoot − commission} lúc chốt. Dương = root trả chi nhánh. */
    @Column(name = "net_transfer", nullable = false, precision = 18, scale = 2)
    @Builder.Default
    private BigDecimal netTransfer = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 20)
    private SettlementDirection direction;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "VND";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private Status status = Status.CLOSED;

    @Column(name = "closed_by_user_id")
    private Integer closedByUserId;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "settled_at")
    private LocalDateTime settledAt;

    @Column(name = "proof_url", length = 500)
    private String proofUrl;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
