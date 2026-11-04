package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmQuoteApprovalDecision;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteApprovalLevel;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Một quyết định duyệt/từ chối báo giá. Chỉ ghi khi đã có quyết định, nên không có trạng thái "đang chờ".
 *
 * <p>Giữ TOÀN BỘ lịch sử, kể cả sau khi báo giá APPROVED bị sửa về DRAFT rồi duyệt lại: nhật ký trả lời được "ai đã
 * duyệt mức chiết khấu này" sau nhiều vòng. Dòng AUTO là hệ thống chốt vì mức chiết khấu nằm trong khung rep.</p>
 */
@Entity
@Table(name = "crm_quote_approvals")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmQuoteApproval {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quote_id", nullable = false)
    private Integer quoteId;

    /** Bản số liệu đã duyệt; quote sửa sau đó tăng revision và approval cũ vẫn giữ số cũ. */
    @Column(name = "quote_revision", nullable = false)
    @Builder.Default
    private Integer quoteRevision = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private CrmQuoteApprovalLevel level;

    @Column(name = "approver_user_id")
    private Integer approverUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CrmQuoteApprovalDecision decision;

    @Nationalized
    @Column(length = 500)
    private String reason;

    @Column(name = "discount_pct", precision = 5, scale = 2)
    private BigDecimal discountPct;

    @Column(precision = 18, scale = 2)
    private BigDecimal subtotal;

    @Column(precision = 18, scale = 2)
    private BigDecimal total;

    /** Các dòng tại đúng thời điểm duyệt; không đọc lại bảng dòng đã bị sửa. */
    @Column(name = "lines_snapshot", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> linesSnapshot;

    @Column(name = "decided_at", nullable = false)
    private LocalDateTime decidedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (decidedAt == null) decidedAt = now;
        if (createdAt == null) createdAt = now;
    }
}
