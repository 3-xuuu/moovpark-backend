package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;

/**
 * Course — Khóa học thuộc Partner, gắn với AcademicProgram.
 * <p>
 * WHY: .NET stored Activities as raw JSON string in TEXT column.
 * Java refactors to typed {@link CourseActivities} + JSONB for proper storage.
 */
@Entity
@Table(name = "courses")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Course extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private int partnerId;

    private String title;
    private String level;

    @Column(name = "file_url")
    private String fileUrl;

    @Column(name = "total_lessons")
    private Integer totalLessons;

    /**
     * WHY: JSONB thay vì TEXT — structured data, type-safe deserialization.
     * Stores Activities table (columns + rows) as typed value object.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "content", columnDefinition = "nvarchar(max)")
    private CourseActivities activities;

    @Column(name = "program_id", nullable = false)
    private int programId;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id", insertable = false, updatable = false)
    private AcademicProgram program;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @OneToMany(mappedBy = "course", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReportTemplate> reportTemplates = new ArrayList<>();

    @OneToMany(mappedBy = "course", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Lesson> lessons = new ArrayList<>();
}
