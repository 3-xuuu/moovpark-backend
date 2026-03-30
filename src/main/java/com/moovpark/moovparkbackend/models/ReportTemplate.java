package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

/** Template mẫu nhận xét của Partner/Course. */
@Entity
@Table(name = "report_templates")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "course_id")
    private Integer courseId;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", insertable = false, updatable = false)
    private Course course;
}
