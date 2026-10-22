package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.EnrollmentExitType;
import com.moovpark.moovparkbackend.models.enums.ExitOutcome;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

/**
 * Bản ghi bất biến của một lần rút lớp (V52, docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6): số liệu lúc rút, kết quả tiền, người
 * quyết định và lý do. Là chứng từ để kế toán đối chiếu khoản đảo doanh thu {@code ENROLLMENT_REFUND} và khoản điểm cộng
 * vào ví. Chỉ thêm, không sửa sau khi lần rút hoàn tất.
 */
@Entity
@Table(name = "enrollment_exits")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class EnrollmentExit extends BaseEntity {
    @Column(name="cancellation_choice_id") private Integer cancellationChoiceId;

    /** Node sở hữu lớp (trung tâm hoặc chi nhánh) — nơi doanh thu được ghi. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    /** Đơn đăng ký đã thu tiền của lần ghi danh này; null khi học viên được xếp lớp trực tiếp (không có khoản thu). */
    @Column(name = "registration_request_id")
    private Integer registrationRequestId;

    @Enumerated(EnumType.STRING)
    @Column(name = "exit_type", nullable = false, length = 20)
    private EnrollmentExitType exitType;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 20)
    private ExitOutcome outcome;

    @Column(name = "total_sessions", nullable = false)
    private int totalSessions;

    @Column(name = "used_sessions", nullable = false)
    private int usedSessions;

    @Column(name = "forfeited_sessions", nullable = false)
    private int forfeitedSessions;

    @Column(name = "paid_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal paidAmount;

    /** Mức hệ thống gợi ý theo chính sách lúc rút (chụp lại để xem sau này nhân viên có vượt gợi ý không). */
    @Column(name = "suggested_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal suggestedAmount;

    @Column(name = "suggested_rule", length = 24)
    private String suggestedRule;

    /** Số tiền thực trả lại (tín dụng hoặc hoàn ngoài hệ thống). 0 với NO_REFUND. */
    @Column(name = "amount_returned", nullable = false, precision = 18, scale = 2)
    private BigDecimal amountReturned;

    /** Lần nạp điểm sinh ra khi quy đổi thành tín dụng (WALLET_CREDIT). */
    @Column(name = "point_topup_id")
    private Integer pointTopupId;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    /** Số chứng từ / ghi chú hoàn tiền ngoài hệ thống (REFUNDED_OUTSIDE). */
    @Column(name = "external_ref", length = 200)
    private String externalRef;

    @Column(name = "actor_user_id")
    private Integer actorUserId;
}
