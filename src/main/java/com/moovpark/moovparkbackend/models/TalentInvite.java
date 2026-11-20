package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Lời mời ứng tuyển của một tổ chức gửi một gia sư công khai cho một tin của mình (V180). Miễn phí, không có chat. */
@Entity
@Table(name = "talent_invites")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentInvite extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "talent_profile_id", nullable = false)
    private Integer talentProfileId;

    @Column(name = "job_post_id", nullable = false)
    private Integer jobPostId;
}
