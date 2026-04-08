package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Banner — Ảnh quảng cáo của Partner trên app.
 * WHY: Mỗi partner tối đa 3 banner active — business rule từ .NET legacy.
 */
@Entity
@Table(name = "banners")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Banner extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    private String image;
    private String link;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
