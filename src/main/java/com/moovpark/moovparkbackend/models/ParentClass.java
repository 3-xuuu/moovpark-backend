package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ParentClass — Bảng trung gian M:N giữa Parent và Class.
 */
@Entity
@Table(name = "parent_classes")
@IdClass(ParentClass.ParentClassId.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParentClass {

    @Id
    @Column(name = "parent_id")
    private int parentId;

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
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;

    // --- Composite Key class ---

    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ParentClassId implements Serializable {
        private int parentId;
        private int classId;
    }
}
