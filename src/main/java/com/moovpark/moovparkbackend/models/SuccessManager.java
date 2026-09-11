package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Đối tác thành công — CSM phụ trách nhà đầu tư sau ký kết (mục 10 kế hoạch portal). */
@Entity
@Table(name = "success_managers")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuccessManager {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "TEXT", nullable = false)
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    @Column(name = "avatar_url", columnDefinition = "TEXT")
    private String avatarUrl;

    @Column(name = "sla_response_hours", nullable = false)
    @Builder.Default
    private int slaResponseHours = 24;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
