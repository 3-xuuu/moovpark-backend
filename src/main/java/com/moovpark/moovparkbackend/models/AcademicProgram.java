package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Chương trình học (AcademicProgram) — tập hợp nhiều Course theo cấu trúc chương trình.
 * WHY: Đổi tên sang AcademicProgram vì 'Program' là reserved class trong java.lang.
 */
@Entity
@Table(name = "programs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcademicProgram {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @OneToMany(mappedBy = "program", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Course> courses = new ArrayList<>();
}
