package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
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
     * DTO cho JSON mapping.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReportDetailInfo {
        private Integer templateId;
        private String templateTitle;
        private String value;
    }
}
