package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PayrollAdvanceStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Một lần giáo viên trả theo buổi xin nhận trước phần lương đã kiếm trong tháng (V83.4). Trung tâm tự chuyển khoản rồi ghi
 * nhận {@link PayrollAdvanceStatus#PAID}; khoản đó thành dòng khấu trừ ở kỳ lương kế tiếp ({@link #settledPeriodId}).
 */
@Entity
@Table(name = "payroll_advances")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayrollAdvance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** Đơn vị ký hợp đồng lương (root hoặc chi nhánh tự chạy lương) — cũng là đơn vị trừ lại khoản ứng. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "teacher_id", nullable = false)
    private Integer teacherId;

    /** Ngày mùng 1 của tháng có các buổi được ứng. */
    @Column(nullable = false)
    private LocalDate period;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 10)
    private String currency;

    /** Đơn giá/buổi của hợp đồng lúc xin, để đối chiếu. */
    @Column(name = "rate_per_session", nullable = false, precision = 14, scale = 2)
    private BigDecimal ratePerSession;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PayrollAdvanceStatus status;

    @Column(length = 500)
    private String note;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "decided_by")
    private Integer decidedBy;

    /** Kỳ lương đã trừ lại khoản này; null = chưa trừ. */
    @Column(name = "settled_period_id")
    private Integer settledPeriodId;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
