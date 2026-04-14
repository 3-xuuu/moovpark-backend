package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.util.ArrayList;
import java.util.List;

/**
 * ClassEntity — Lớp học thuộc Partner.
 */
@Entity
@Table(name = "classes")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ClassEntity extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private int partnerId;

    @Nationalized
    @Column(name = "class_name")
    private String className;

    @Nationalized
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

    // ──────────────────── Domain Behavior ────────────────────

    /** WHY: Capacity check là business rule — thuộc về entity, không phải service. */
    public boolean hasCapacity(int currentStudentCount) {
        return capacity == null || currentStudentCount < capacity;
    }

    public int activeStudentCount() {
        return (int) studentClasses.stream().filter(sc -> !sc.isWithdrawn()).count();
    }
}
