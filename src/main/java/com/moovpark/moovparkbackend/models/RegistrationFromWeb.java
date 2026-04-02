package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * RegistrationFromWeb — Đăng ký khóa học từ website công khai.
 */
@Entity
@Table(name = "registration_from_webs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class RegistrationFromWeb extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private int partnerId;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String message;

    private String phone;

    @Column(name = "course_data_id", nullable = false)
    private int courseDataId;

    @Column(name = "create_at")
    private LocalDateTime createAt;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_data_id", insertable = false, updatable = false)
    private CourseData courseData;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
