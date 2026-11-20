package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Danh tính đăng nhập Talent Lite: email (đăng nhập bằng OTP) thuộc tổ chức {@code partnerId}.
 *
 * <p>WHY không dùng bảng {@code users}: tài khoản trong {@code users} vào được /admin và /api/partner/**. Lite chỉ được
 * dùng khu /api/talent/employer/** nên giữ danh tính ở bảng riêng, cùng cách TalentProfile tách khỏi users.
 * Tạm thời mỗi tổ chức một thành viên (V174).</p>
 */
@Entity
@Table(name = "talent_employer_members")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentEmployerMember extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** Mã hoá at rest — tra cứu qua {@link #emailHash}. */
    @Column(columnDefinition = "TEXT", nullable = false)
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    /** HMAC(email chữ thường) — UNIQUE, mỗi email chỉ thuộc một tổ chức Lite. */
    @Column(name = "email_hash", length = 64, nullable = false)
    private String emailHash;
}
