package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Tổ chức Talent Lite đã mở liên hệ một gia sư công khai (V180). Duy nhất theo (partner, gia sư): trả một lần, xem mãi.
 * {@code creditsCharged = 0} khi gia sư đã tự ứng tuyển vào tin của tổ chức (liên hệ vốn đã hiện cho tổ chức).
 */
@Entity
@Table(name = "talent_contact_unlocks")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentContactUnlock extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "talent_profile_id", nullable = false)
    private Integer talentProfileId;

    @Column(name = "credits_charged", nullable = false)
    private long creditsCharged;
}
