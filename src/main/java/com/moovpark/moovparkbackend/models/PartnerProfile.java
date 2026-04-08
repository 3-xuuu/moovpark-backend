package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ProfileType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * PartnerProfile — Gộp Academic + Sales + Reception.
 * <p>
 * WHY: .NET có 3 bảng giống nhau 100% (userId, partnerId, fullName, phoneNumber, emailAddress).
 * Vi phạm nguyên tắc DRY nghiêm trọng. Gộp thành 1 entity duy nhất với {@link ProfileType} discriminator.
 */
@Entity
@Table(name = "partner_profiles")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PartnerProfile extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "profile_type", nullable = false)
    private ProfileType profileType;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "full_name")
    private String fullName;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Column(name = "email_address")
    private String emailAddress;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
