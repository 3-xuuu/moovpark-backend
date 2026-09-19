package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Tenant-level entitlement for a separately priced Professional add-on. */
@Entity
@Table(
        name = "flexible_addon_subscriptions",
        uniqueConstraints = @UniqueConstraint(
                name = "uc_flexible_addon_root_code",
                columnNames = {"root_partner_id", "addon_code"})
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlexibleAddonSubscription {

    public enum Status { TRIALING, ACTIVE, EXPIRED, CANCELLED }
    public enum Source { SELF_SERVE, BUNDLED, GRANDFATHERED, CONTRACT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "addon_code", nullable = false, length = 40)
    private FlexibleAddonCode addonCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Source source;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "trial_ends_at")
    private LocalDateTime trialEndsAt;

    @Column(name = "current_period_end")
    private LocalDateTime currentPeriodEnd;

    @Column(name = "cancel_at_period_end", nullable = false)
    @Builder.Default
    private Boolean cancelAtPeriodEnd = false;

    /** Records acceptance of renewal pricing; the current VNPAY flow still needs payment confirmation. */
    @Column(name = "renewal_terms_accepted", nullable = false)
    @Builder.Default
    private Boolean renewalTermsAccepted = false;

    @Column(name = "renewal_terms_accepted_at")
    private LocalDateTime renewalTermsAcceptedAt;

    @Column(name = "terms_version", length = 40)
    private String termsVersion;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
