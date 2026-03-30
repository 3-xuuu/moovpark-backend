package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Khóa học (Course) — thuộc một Program, chứa nhiều Lesson.
 * TotalLessons là denormalization field để tra cứu nhanh mà không cần COUNT(*).
 */
@Entity
@Table(name = "courses")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "program_id", nullable = false)
    private Integer programId;

    private String title;
    private String level;

    @Column(name = "file_url")
    private String fileUrl;

    @Column(name = "total_lessons")
    private Integer totalLessons;

    @Column(columnDefinition = "TEXT")
    private String content;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id", insertable = false, updatable = false)
    private AcademicProgram program;

    // WHY: Cascade PERSIST,MERGE (không ALL) vì Lesson không nên tự xóa khi Course bị detach
    @OneToMany(mappedBy = "course", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<Lesson> lessons = new ArrayList<>();

    @OneToMany(mappedBy = "course", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReportTemplate> reportTemplates = new ArrayList<>();
}
