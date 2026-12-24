package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Đối tác độc quyền một tỉnh/thành. Cũng là khách hàng: {@code investmentId} là tài khoản Portal của họ. */
@Entity
@Table(name = "master_franchises")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class MasterFranchise {
    public static final String ACTIVE = "ACTIVE";
    public static final String ENDED = "ENDED";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "investment_id")
    private Integer investmentId;
    @Column(nullable = false)
    private String name;
    @Column(nullable = false, length = 2)
    private String country;
    @Column(nullable = false, length = 120)
    private String province;

    @Column(name = "province_key", nullable = false, length = 120)
    private String provinceKey;
    @Column(name = "term_start", nullable = false)
    private LocalDate termStart;
    @Column(name = "term_end", nullable = false)
    private LocalDate termEnd;
    @Column(nullable = false, length = 16)
    @Builder.Default
    private String status = ACTIVE;
    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
