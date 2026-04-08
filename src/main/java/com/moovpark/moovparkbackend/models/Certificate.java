package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Certificate — Chứng chỉ của Teacher.
 * WHY: Teacher có thể upload nhiều chứng chỉ (bằng cấp, certification, v.v.)
 */
@Entity
@Table(name = "certificates")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Certificate extends BaseEntity {

    @Column(name = "teacher_id", nullable = false)
    private Integer teacherId;

    @Column(name = "file_url", nullable = false)
    private String fileUrl;

    @Column(name = "expiry_date")
    private LocalDateTime expiryDate;

    private String title;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;
}
