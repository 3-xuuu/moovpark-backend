package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * AcademicProgram — Chương trình đào tạo.
 * WHY: Maps từ .NET "Program" entity (trùng tên với java.lang.Program, nên đổi tên).
 */
@Entity
@Table(name = "programs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademicProgram extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private int partnerId;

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
