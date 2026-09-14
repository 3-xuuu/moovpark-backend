package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ActivationChannel;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Mã kích hoạt 1 lần cho tài khoản tạo hộ (import Excel, convert lead).
 *
 * <p>Thay cho mật khẩu mặc định chung. Tài khoản sinh ra ở {@code users.is_active=false}
 * + mật khẩu ngẫu nhiên không ai biết; người dùng nhập mã (hoặc bấm link) để tự đặt
 * mật khẩu, lúc đó mới bật is_active.
 *
 * <p>Chỉ lưu SHA-256 của mã. Phát lại mã = thêm dòng mới, dòng cũ bị vô hiệu bằng
 * {@code usedAt} (không xoá để còn vết).
 */
@Entity
@Table(name = "account_activations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountActivation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ActivationChannel channel;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    /** users.id của staff phát mã; null khi hệ thống tự phát (import). */
    @Column(name = "issued_by")
    private Integer issuedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    public boolean isUsable(LocalDateTime now) {
        return usedAt == null && expiresAt.isAfter(now);
    }
}
