package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;

/**
 * Course â€” KhÃ³a há»c thuá»™c Partner, gáº¯n vá»›i AcademicProgram.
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

    @Nationalized
    private String title;

    /** I18n cache cho title. */
    @Column(name = "title_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> titleI18n;

    @Nationalized
    private String level;

    @Column(name = "level_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> levelI18n;

    @Column(name = "file_url")
    private String fileUrl;

    @Column(name = "total_lessons")
    private Integer totalLessons;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "content", columnDefinition = "TEXT")
    private CourseActivities activities;

    @Column(name = "program_id", nullable = false)
    private int programId;

    // --- Relationships ---

    /**
     * FALSE = an khoi trang public. Khong dong toi quyen xem trong admin.
     *
     * <p>WHY can cot nay? Truy van public truoc day khong loc gi — moi khoa hoc vua tao,
     * ke ca ban dang soan do, len web ngay lap tuc va center khong co cach nao an di.</p>
     */
    @Column(name = "is_visible", nullable = false)
    @Builder.Default
    private boolean isVisible = true;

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
