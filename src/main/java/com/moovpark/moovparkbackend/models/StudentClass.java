package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * StudentClass — Bảng trung gian M:N giữa Student và Class.
 * WHY: Sử dụng @IdClass thay vì @EmbeddedId vì readability tốt hơn cho composite key đơn giản.
 */
@Entity
@Table(name = "student_classes")
@IdClass(StudentClass.StudentClassId.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentClass {

    @Id
    @Column(name = "student_id")
    private int studentId;

    @Id
    @Column(name = "class_id")
    private int classId;

    @Column(name = "registration_date")
    private LocalDateTime registrationDate;

    @Column(name = "is_withdrawn")
    @Builder.Default
    private boolean isWithdrawn = false;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;

    // --- Composite Key class ---

    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StudentClassId implements Serializable {
        private int studentId;
        private int classId;
    }
}
