package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Thẻ MoovPass của Partner (đơn vị phát hành thẻ).
 * WHY: Đây là bản sao isomophic của Partner dành riêng cho hệ thống MoovPass,
 *      tách biệt để ownership logic không ảnh hưởng cross-domain.
 */
@Entity
@Table(name = "partner_moov_passes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PartnerMoovPass {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "center_id")
    private Integer centerId;

    @Column(name = "user_id")
    private String userId;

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

    private String status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "is_verified")
    @Builder.Default
    private boolean isVerified = false;

    private String image;

    @Column(name = "is_trial")
    @Builder.Default
    private boolean isTrial = false;

    @Column(name = "trial_start_date")
    private LocalDateTime trialStartDate;

    @Column(name = "trial_end_date")
    private LocalDateTime trialEndDate;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "center_id", insertable = false, updatable = false)
    private Center center;

    @OneToMany(mappedBy = "partnerMoovPass", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Staff> staffs = new ArrayList<>();
}
