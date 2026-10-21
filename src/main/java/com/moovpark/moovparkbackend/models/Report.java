package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Nháº­n xÃ©t Ä‘á»‹nh ká»³ cá»§a Teacher vá» Student.
 */
@Entity
@Table(name = "reports")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Report extends BaseEntity {

    @Column(name = "class_id")
    private Integer classId;

    /**
     * Root tenant (Complex/Center) cua report.
     *
     * <p>WHY rootTenantId thay vi partnerId (V20260516):
     * Report la quan sat Teacher (root pool) ve Student (root pool).
     * Anchor o root cho phep:
     *   - Admin CENTER/COMPLEX thay toan bo report cua pool ho.
     *   - Teacher dao tao cross-zone van thay record o cung 1 cho.
     *   - Template chuan hoa 1 bo cho ca Complex (consistency).</p>
     *
     * <p>Zone scope van suy duoc qua {@code classEntity.partnerId} (class
     * gan voi zone) khi can filter theo zone metadata.</p>
     */
    @Column(name = "root_tenant_id")
    private Integer rootTenantId;

    @Column(name = "program_id")
    private Integer programId;

    /**
     * Template document mà report này điền theo (Phase 2, V20260602). Loose ref
     * (không @ManyToOne FK cứng): cho phép xoá template mà report cũ vẫn đọc được
     * (label đã snapshot trong {@link #results}).
     */
    @Column(name = "report_template_id")
    private Integer reportTemplateId;

    // Cấp độ học viên tại thời điểm báo cáo (vd "K2", "N1"). Nhập lúc tạo report,
    // không gắn cứng trên template (V20260603_03).
    @Column(name = "level", length = 50)
    private String level;

    /**
     * Luôn SESSION từ V47 (CHECK ck_reports_session_only): phiếu tổng kết theo kỳ là {@link PeriodReport}.
     * Cột giữ lại để không đổi hợp đồng JSON với client.
     */
    @Column(name = "period_type", length = 20, nullable = false)
    @Builder.Default
    private String periodType = "SESSION";

    // Kỳ học (vd "TERM 2") khi periodType=TERM. Default lấy từ template lúc tạo.
    @Column(name = "term", length = 50)
    private String term;

    @Column(name = "student_id")
    private Integer studentId;

    @Column(name = "teacher_id")
    private Integer teacherId;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Column(name = "file_url")
    private String fileUrl;

    /**
     * Ngày của buổi học mà report này đánh giá (V20260523).
     *
     * <p>WHY tách khỏi {@code createdAt}: createdAt là audit timestamp (lúc
     * teacher bấm Generate). Teacher có thể tạo report ngày 23 cho buổi học
     * ngày 28 → cần field riêng để FE lọc/hiển thị theo ngày buổi học, không
     * phải ngày tạo. Xem migration V20260523_01.</p>
     *
     * <p>WHY {@link LocalDate} (không LocalDateTime): buổi học anchor ở ngày,
     * không có giờ cụ thể trong context report → tránh sai lệch timezone.</p>
     */
    @Column(name = "session_date")
    private LocalDate sessionDate;

    /** GV lưu report từ nháp Moov AI (plan AI_SERVICE §7.2). */
    @Column(name = "ai_draft_used", nullable = false)
    @Builder.Default
    private boolean aiDraftUsed = false;

    /** Levenshtein(nháp AI, bản lưu) / max(len): 0 = duyệt mù, 1 = viết lại hết. NULL = không dùng AI. */
    @Column(name = "ai_draft_edit_ratio", precision = 5, scale = 4)
    private java.math.BigDecimal aiDraftEditRatio;

    /** Teacher submits as PENDING; only APPROVED reports are visible to parents. */
    @Column(name = "status", length = 20, nullable = false)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "approved_by_user_id")
    private Integer approvedByUserId;

    /** Các ý chính AI sinh ra, được lưu cùng report để GV/admin/phụ huynh xem lại. */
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

    /**
     * Káº¿t quáº£ Ä‘Ã¡nh giÃ¡ theo tá»«ng tiÃªu chÃ­ (Template metrics).
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detail_results", columnDefinition = "TEXT")
    @Builder.Default
    private List<ReportDetailInfo> results = new ArrayList<>();

    // --- Relationships (Lazy) ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id", insertable = false, updatable = false)
    private AcademicProgram program;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "root_tenant_id", insertable = false, updatable = false)
    private Partner rootTenant;

    /**
     * DTO cho JSON mapping — 1 dòng kết quả chấm.
     *
     * <p>Legacy (template phẳng): {templateId, templateTitle, value}.
     * Phase 2 (structured template): {criterionId, sectionId, label, value} —
     * label được snapshot để PDF/đọc lại không vỡ nếu template đổi sau này.</p>
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReportDetailInfo {
        private Integer templateId;     // legacy flat-template id
        private String templateTitle;   // legacy
        private Integer criterionId;    // structured criterion id
        private Integer sectionId;      // structured section id
        private String label;           // snapshot nhãn tiêu chí
        private String value;           // giá trị chấm (CHECK="1"/STARS/SCALE/TEXT)
    }
}
