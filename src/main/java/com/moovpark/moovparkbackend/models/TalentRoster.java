package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TalentRosterStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Trung tâm gia sư đăng hộ một gia sư (V182). Chỉ {@link TalentRosterStatus#CONSENTED} mới có tác dụng công khai.
 * {@code invitedName}/{@code invitedEmail} là đúng những gì trung tâm tự gõ, để trung tâm nhận ra dòng của mình mà không
 * thấy thêm dữ liệu nào của gia sư.
 */
@Entity
@Table(name = "talent_roster")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentRoster extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "talent_profile_id", nullable = false)
    private Integer talentProfileId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private TalentRosterStatus status;

    @Nationalized
    @Column(name = "invited_name", length = 150)
    private String invitedName;

    @Column(name = "invited_email", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String invitedEmail;

    @Column(name = "invited_at", nullable = false)
    private LocalDateTime invitedAt;

    @Column(name = "consented_at")
    private LocalDateTime consentedAt;

    @Column(name = "consent_text_version", length = 20)
    private String consentTextVersion;

    @Column(name = "consent_ip_hash", length = 64)
    private String consentIpHash;

    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @Column(name = "token_expires_at")
    private LocalDateTime tokenExpiresAt;

    /** Kết thúc dòng: huỷ token để link trong email chết ngay. */
    public void end(TalentRosterStatus terminal) {
        this.status = terminal;
        this.endedAt = LocalDateTime.now();
        if (terminal == TalentRosterStatus.WITHDRAWN) this.withdrawnAt = this.endedAt;
        this.tokenHash = null;
        this.tokenExpiresAt = null;
    }
}
