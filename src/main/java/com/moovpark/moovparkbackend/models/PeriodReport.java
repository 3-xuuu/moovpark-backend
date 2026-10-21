package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.assessment.AssessmentEngine;
import com.moovpark.moovparkbackend.assessment.ReportSignature;
import com.moovpark.moovparkbackend.models.enums.ReportStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Phiếu kỳ — đánh giá 1 học viên trong 1 lớp, 1 kỳ; thành phần của học bạ (V47, docs/HOC_BA_DIEN_TU_PLAN.md).
 *
 * <p>Dòng này giữ nội dung ĐANG SỬA. Cái người khác đọc (phụ huynh, PDF, AI, growth profile, churn) là bản chụp trong
 * {@link ReportRevision} có {@code revisionNo == publishedRevisionNo} — nhờ vậy sửa / đính chính không làm phụ huynh mất
 * phiếu đang xem (luật 1).</p>
 *
 * <p>Khác {@link Report} (nhận xét theo buổi): phiếu này luôn gắn kỳ + lớp, có vòng đời và bị khoá cùng kỳ.</p>
 */
@Entity
@Table(name = "period_reports")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PeriodReport extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "period_id", nullable = false)
    private Integer periodId;

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "teacher_id")
    private Integer teacherId;

    /** Mẫu đánh giá đang dùng (thay bằng phiên bản khung ở H2). */
    @Column(name = "report_template_id")
    private Integer reportTemplateId;

    /** Phiên bản khung đánh giá của phiếu (V56); null = phiếu theo mẫu cũ. Chốt lúc tạo phiếu, không đổi. */
    @Column(name = "framework_id")
    private Integer frameworkId;

    /** Điểm / mức giáo viên nhập theo mục của khung. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "framework_entries", columnDefinition = "TEXT")
    @Builder.Default
    private List<AssessmentEngine.Entry> frameworkEntries = new ArrayList<>();

    /** Kết quả do engine tính từ {@link #frameworkEntries}; client không bao giờ gửi (luật 9). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "framework_results", columnDefinition = "TEXT")
    private AssessmentEngine.Output frameworkResults;

    /** Giá trị trường tuỳ biến {mã: giá trị} (V67); đã chuẩn hoá bởi CustomFieldService, nằm trong bản chụp mỗi revision. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_fields", columnDefinition = "TEXT")
    @Builder.Default
    private java.util.Map<String, Object> customFields = new java.util.LinkedHashMap<>();

    /** Nhận xét theo môn ({mã mục cấp 1: chữ}), do giáo viên môn viết (V77). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "subject_comments", columnDefinition = "TEXT")
    @Builder.Default
    private java.util.Map<String, String> subjectComments = new java.util.LinkedHashMap<>();

    /** Ai cập nhật phần nào lần cuối ({mã mục cấp 1: {teacherId, at}}) để giáo viên chủ nhiệm biết phần nào do ai (V77). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "part_updates", columnDefinition = "TEXT")
    @Builder.Default
    private java.util.Map<String, java.util.Map<String, Object>> partUpdates = new java.util.LinkedHashMap<>();

    @Column(length = 50)
    private String level;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detail_results", columnDefinition = "TEXT")
    @Builder.Default
    private List<Report.ReportDetailInfo> results = new ArrayList<>();

    @Column(name = "ai_draft_used", nullable = false)
    @Builder.Default
    private boolean aiDraftUsed = false;

    @Column(name = "ai_draft_edit_ratio", precision = 5, scale = 4)
    private BigDecimal aiDraftEditRatio;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ai_strengths", columnDefinition = "TEXT")
    @Builder.Default
    private List<String> aiStrengths = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ai_improvements", columnDefinition = "TEXT")
    @Builder.Default
    private List<String> aiImprovements = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ai_next_steps", columnDefinition = "TEXT")
    @Builder.Default
    private List<String> aiNextSteps = new ArrayList<>();

    /** Chuỗi chữ ký của bản đang xử lý; mỗi revision chụp riêng để bản phát hành không đổi. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "signature_chain", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<ReportSignature> signatureChain = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private ReportStatus status = ReportStatus.DRAFT;

    /** Số bước duyệt đã qua (0 = chưa bước nào). Bằng số bước của kỳ thì phiếu APPROVED. */
    @Column(name = "approval_step", nullable = false)
    @Builder.Default
    private int approvalStep = 0;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "returned_reason", length = 500)
    private String returnedReason;

    /** Số revision đã ghi; revision kế tiếp là {@code currentRevision + 1}. */
    @Column(name = "current_revision", nullable = false)
    @Builder.Default
    private int currentRevision = 0;

    /** Revision đang là bản đã phát hành; null = chưa từng được duyệt. */
    @Column(name = "published_revision_no")
    private Integer publishedRevisionNo;

    /** Từ lúc này phụ huynh thấy bản đã phát hành; null = chưa công bố. */
    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    /** Số bản phát hành đã nhắc phụ huynh bấm "Đã xem" (V75); đính chính xong phát hành bản mới thì được nhắc lại. */
    @Column(name = "ack_reminded_revision")
    private Integer ackRemindedRevision;

    /** Kỳ khoá khi phiếu chưa được duyệt, người khoá chọn không phát hành phiếu này. */
    @Column(name = "not_released", nullable = false)
    @Builder.Default
    private boolean notReleased = false;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "approved_by_user_id")
    private Integer approvedByUserId;

    /** Xoá mềm — chỉ phiếu chưa từng được duyệt xoá được. */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    public boolean hasBeenPublished() {
        return publishedRevisionNo != null;
    }

    /** Phụ huynh đọc được bản đã phát hành chưa (đã duyệt, tới ngày công bố, không bị đánh dấu không phát hành). */
    public boolean isReleasedAt(LocalDateTime now) {
        return deletedAt == null && !notReleased && publishedRevisionNo != null
                && releasedAt != null && !releasedAt.isAfter(now);
    }
}
