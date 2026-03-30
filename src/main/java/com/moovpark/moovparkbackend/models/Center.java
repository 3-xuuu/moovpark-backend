package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Trung tâm (Center) — đơn vị tổ chức cao nhất trong hệ phân cấp MoovPark.
 * Một Center có thể quản lý nhiều Partner và nhiều PartnerMoovPass.
 */
@Entity
@Table(name = "centers")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Center {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "country_id")
    private Integer countryId;

    @Column(name = "center_name")
    private String centerName;

    private String address;
    private String phone;
    private String email;
    private String avt;

    @Column(name = "cover_avt")
    private String coverAvt;

    @Column(columnDefinition = "TEXT")
    private String introduction;

    // WHY: Dùng String thay vì enum để cho phép mở rộng trạng thái mà không cần migration DB
    private String status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    private String image;

    // --- Relationships ---
    @OneToMany(mappedBy = "center", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Partner> partners = new ArrayList<>();

    @OneToMany(mappedBy = "center", fetch = FetchType.LAZY)
    @Builder.Default
    private List<PartnerMoovPass> partnerMoovPasses = new ArrayList<>();
}
