package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Quy tắc chia vùng cho sales: khách ở (nước, tỉnh) thuộc người này. Tỉnh null = cả nước; tiền tố mã bưu chính null = mọi
 * mã bưu chính. Chỉ dùng cho khách CHƯA có người phụ trách (khách đã có chủ giữ nguyên), xem {@code CrmRoutingService}.
 */
@Entity
@Table(name = "crm_territory_rules")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmTerritoryRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "country", nullable = false, length = 2)
    private String country;

    @Column(name = "subdivision_code", length = 40)
    private String subdivisionCode;

    @Column(name = "postal_prefix", length = 10)
    private String postalPrefix;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
