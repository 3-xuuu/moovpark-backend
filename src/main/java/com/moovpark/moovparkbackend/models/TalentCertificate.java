package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/** Chứng chỉ gia sư tự khai (V104_3), file tuỳ chọn. {@link #verifiedAt} do admin MoovPark đặt sau khi xem file. */
@Entity
@Table(name = "talent_certificates")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentCertificate extends BaseEntity {

    @Column(name = "talent_profile_id", nullable = false)
    private Integer talentProfileId;

    @Nationalized
    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "file_url", length = 500)
    private String fileUrl;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "verified_by_user_id")
    private Integer verifiedByUserId;
}
