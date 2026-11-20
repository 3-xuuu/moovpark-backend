package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/** Token quản lý lớp của phụ huynh: chỉ lưu SHA-256 (V181). */
@Entity
@Table(name = "talent_class_tokens")
@Getter @Setter @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class TalentClassToken extends BaseEntity {
    @Column(nullable = false) private Integer classId;
    @Column(nullable = false, length = 64) private String tokenHash;
    @Column(nullable = false) private LocalDateTime expiresAt;
}
