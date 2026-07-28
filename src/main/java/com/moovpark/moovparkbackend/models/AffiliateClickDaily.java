package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/**
 * Đếm click link giới thiệu GỘP THEO NGÀY (code + landing + ngày). KHÔNG lưu
 * từng click riêng — tránh phình bảng + bot bơm số liệu dễ hơn khi mỗi click
 * là 1 row có thể soi UNIQUE constraint. Đủ cho dashboard "số lượt click".
 */
@Entity
@Table(name = "affiliate_clicks_daily")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AffiliateClickDaily {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, length = 12)
    private String code;

    /** Trang đích: home | professional | licensing | franchise. */
    @Column(name = "landing", nullable = false, length = 50)
    private String landing;

    @Column(name = "click_date", nullable = false)
    private LocalDate clickDate;

    @Column(name = "click_count", nullable = false)
    @Builder.Default
    private Integer clickCount = 0;
}
