package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Đề nghị tái tục của trung tâm cho một học viên (V65). Đề nghị còn OFFERED giữ một chỗ của lớp đích. */
@Entity
@Table(name = "renewal_offers")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RenewalOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "from_class_id", nullable = false)
    private Integer fromClassId;

    @Column(name = "to_class_id", nullable = false)
    private Integer toClassId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private RenewalOfferStatus status = RenewalOfferStatus.OFFERED;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "offered_at", nullable = false)
    @Builder.Default
    private LocalDateTime offeredAt = LocalDateTime.now();

    @Column(name = "priority_hold_until", nullable = false)
    private LocalDateTime priorityHoldUntil;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "registration_request_id")
    private Integer registrationRequestId;

    @Column(length = 500)
    private String note;

    @Column(name = "decline_reason", length = 500)
    private String declineReason;

    /** Phần trăm giảm học phí đã hứa lúc phụ huynh nhận đề nghị trước hạn đăng ký sớm; null = không có ưu đãi. */
    @Column(name = "early_bird_percent")
    private Integer earlyBirdPercent;

    public boolean isLive(LocalDateTime now) {
        return status == RenewalOfferStatus.OFFERED && priorityHoldUntil.isAfter(now);
    }
}
