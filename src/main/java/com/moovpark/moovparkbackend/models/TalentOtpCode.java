package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Mã OTP đăng nhập ứng viên (talent.moovpark.com/login). Xem
 * {@code V20260803_01__create_talent_otp_codes.sql} cho lý do tách bảng
 * riêng thay vì gắn vào {@link TalentProfile}.
 */
@Entity
@Table(name = "talent_otp_codes")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentOtpCode extends BaseEntity {

    @Column(columnDefinition = "TEXT", nullable = false)
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    /** HMAC-SHA256(lowercase email) — tra cứu exact-match, NULL = row cũ chưa backfill. */
    @Column(name = "email_hash", length = 64)
    private String emailHash;

    @Column(nullable = false, length = 6)
    private String code;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

    @PrePersist
    @PreUpdate
    void syncEmailIndex() {
        var index = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (index == null) return; // context chưa lên — PiiIndexBackfill sẽ vá.
        this.emailHash = index.hash(email);
    }

}
