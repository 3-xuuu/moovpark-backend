package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/** Người được phép đón một học viên (audit A9-01). Xoá = {@code active=false} để sổ đón về cũ vẫn trỏ được. */
@Entity
@Table(name = "student_pickup_persons")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class StudentPickupPerson extends BaseEntity {

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "full_name", nullable = false, length = 160)
    private String fullName;

    @Column(nullable = false, length = 40)
    private String relationship;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;
}
