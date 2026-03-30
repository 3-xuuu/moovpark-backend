package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Lớp học (ClassEntity) — tên được đổi sang ClassEntity để tránh xung đột với java.lang.Class.
 * Lớp thuộc về một Partner và được giao cho một Teacher giảng dạy.
 */
@Entity
@Table(name = "classes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "class_name")
    private String className;

    @Column(columnDefinition = "TEXT")
    private String note;

    private Integer capacity;

    @Column(name = "teacher_id")
    private Integer teacherId;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;

    @OneToMany(mappedBy = "classEntity", fetch = FetchType.LAZY)
    @Builder.Default
    private List<StudentClass> studentClasses = new ArrayList<>();

    @OneToMany(mappedBy = "classEntity", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ParentClass> parentClasses = new ArrayList<>();
}
