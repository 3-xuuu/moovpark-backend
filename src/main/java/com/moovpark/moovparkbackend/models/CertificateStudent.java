package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * CertificateStudent — Chứng chỉ dành cho học sinh (khác với Certificate của Teacher).
 */
@Entity
@Table(name = "certificate_students")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CertificateStudent extends BaseEntity {

    @Column(name = "student_id", nullable = false)
    private int studentId;

    private String title;
    private String image;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;
}
