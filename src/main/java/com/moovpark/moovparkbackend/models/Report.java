package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;

/**
 * Nhận xét định kỳ của Teacher về Student.
 * 
 * WHY: Triệt tiêu report_details. Lưu trữ các tiêu chí đánh giá trực tiếp qua JSON.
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

    @Column(name = "partner_id")
    private Integer partnerId;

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
     * Kết quả đánh giá theo từng tiêu chí (Template metrics).
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detail_results", columnDefinition = "NVARCHAR(MAX)")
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
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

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
