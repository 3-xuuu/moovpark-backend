package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.assessment.AssessmentEngine;
import com.moovpark.moovparkbackend.models.enums.PlacementTestStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Buổi kiểm tra đầu vào của một lead (V58, docs/VONG_DOI_HOC_VIEN_PLAN.md L3). Kết quả nhập tay: điểm hoặc mức, tuỳ chọn tính
 * theo một khung đánh giá ({@link #resultEntries} / {@link #resultCalc} là JSON của engine). Kết quả có hạn dùng
 * ({@link #validUntil}) để xếp lớp.
 */
@Entity
@Table(name = "placement_tests")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PlacementTest extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    /** Node đang xử lý lead. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "lead_id", nullable = false)
    private Integer leadId;

    /** Khoá bài test nhắm tới (vd khoá tiếng Anh thiếu nhi); nullable = test chung. */
    @Column(name = "course_id")
    private Integer courseId;

    @Column(name = "framework_id")
    private Integer frameworkId;

    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;

    @Column(name = "examiner_staff_id")
    private Integer examinerStaffId;

    @Column(name = "examiner_teacher_id")
    private Integer examinerTeacherId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 12)
    @Builder.Default
    private PlacementTestStatus status = PlacementTestStatus.SCHEDULED;

    @Column(name = "result_score", precision = 9, scale = 3)
    private BigDecimal resultScore;

    @Column(name = "result_level", length = 100)
    private String resultLevel;

    @Column(name = "result_notes", columnDefinition = "TEXT")
    private String resultNotes;

    /** Điểm nhập theo mục của khung, khi có khung. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "result_entries", columnDefinition = "TEXT")
    private List<AssessmentEngine.Entry> resultEntries;

    /** Kết quả BE tính theo khung từ {@link #resultEntries}; client không bao giờ gửi. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "result_calc", columnDefinition = "TEXT")
    private AssessmentEngine.Output resultCalc;

    /** Chứng chỉ ngoài (IELTS, Cambridge…) nộp thay bài test: {name, score, issuedOn}. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "external_certificate", columnDefinition = "TEXT")
    private Map<String, String> externalCertificate;

    @Column(name = "recommended_course_id")
    private Integer recommendedCourseId;

    @Column(name = "valid_until")
    private LocalDate validUntil;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** Đã nhắc lead trước giờ test (V59); null = chưa. */
    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;
}
