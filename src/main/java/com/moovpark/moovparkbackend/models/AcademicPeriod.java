package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PeriodStatus;
import com.moovpark.moovparkbackend.models.enums.ReleaseMode;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Kỳ học — đơn vị chấm và khoá sổ (V46). Có thể lồng nhau qua {@link #parentId} (năm → học kỳ → giữa kỳ / cuối kỳ).
 *
 * <p>{@link #yearId} null khi kỳ do hệ thống tự sinh theo một lớp ({@link #sourceClassId}): trung tâm chỉ khai lớp có
 * ngày vẫn có kỳ để làm học bạ mà không phải dựng năm học trước.</p>
 */
@Entity
@Table(name = "academic_periods")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademicPeriod extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "year_id")
    private Integer yearId;

    @Column(name = "parent_id")
    private Integer parentId;

    @Column(name = "period_type_id", nullable = false)
    private Integer periodTypeId;

    @Column(name = "name_i18n", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private Map<String, String> nameI18n;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    /** Hạn chấm — giờ địa phương của trung tâm. */
    @Column(name = "grading_due_at")
    private LocalDateTime gradingDueAt;

    /** Ngày công bố chung cho phụ huynh (chế độ công bố theo ngày) — giờ địa phương của trung tâm. */
    @Column(name = "release_at")
    private LocalDateTime releaseAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private PeriodStatus status = PeriodStatus.OPEN;

    /** Số bước duyệt phiếu của kỳ, 0–3 (0 = giáo viên nộp là duyệt luôn). Chốt khi kỳ rời OPEN. */
    @Column(name = "approval_steps", nullable = false)
    @Builder.Default
    private int approvalSteps = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "release_mode", nullable = false, length = 16)
    @Builder.Default
    private ReleaseMode releaseMode = ReleaseMode.ON_APPROVE;

    @Column(name = "locked_at")
    private LocalDateTime lockedAt;

    @Column(name = "locked_by_user_id")
    private Integer lockedByUserId;

    /** Lý do của lần mở khoá gần nhất (bắt buộc khi mở khoá). */
    @Column(name = "unlock_reason", length = 500)
    private String unlockReason;

    /** Lớp đã sinh ra kỳ này; null khi kỳ do trung tâm tự tạo. */
    @Column(name = "source_class_id")
    private Integer sourceClassId;

    public boolean isLocked() {
        return status == PeriodStatus.LOCKED;
    }
}
