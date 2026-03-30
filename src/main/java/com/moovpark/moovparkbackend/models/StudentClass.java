package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

/**
 * Bảng nối nhiều-nhiều giữa Student và ClassEntity.
 * Sử dụng @EmbeddedId thay vì composite key riêng lẻ để type-safe hơn.
 */
@Entity
@Table(name = "student_classes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentClass {

    @EmbeddedId
    private StudentClassKey id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("studentId")
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("classId")
    @JoinColumn(name = "class_id")
    private ClassEntity classEntity;

    public ClassEntity getClazz() {
        return classEntity;
    }

    public Integer getClassId() {
        return id != null ? id.getClassId() : null;
    }
}
