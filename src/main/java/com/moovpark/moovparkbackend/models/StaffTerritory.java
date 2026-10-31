package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Lãnh thổ nhân sự — 1 người (sales hoặc accountant) ôm nhiều quốc gia, 1 quốc gia có
 * thể nhiều người cùng role. `role` = SYSTEM_SALES | SYSTEM_ACCOUNTANT, tách 2 vùng
 * trong cùng bảng vì luật lọc giống hệt nhau — xem InvestmentAccessGuard.
 */
@Entity
@Table(name = "staff_territories")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@IdClass(StaffTerritory.Key.class)
public class StaffTerritory {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Id
    @Column(name = "country", length = 2)
    private String country;

    @Id
    @Column(name = "role", length = 24)
    private String role;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    /**
     * Giám đốc nước: thấy mọi khách của nước này trong CRM và được đổi người phụ trách. Mặc định false để dòng cũ giữ
     * nguyên nghĩa (sales/kế toán/marketing thường).
     */
    @Column(name = "is_manager", nullable = false)
    @Builder.Default
    private boolean manager = false;

    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Key implements Serializable {
        private Long userId;
        private String country;
        private String role;
    }
}
