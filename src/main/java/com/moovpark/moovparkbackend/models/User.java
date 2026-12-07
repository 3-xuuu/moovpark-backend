package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.UserRole;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(name = "users")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class User extends BaseEntity implements UserDetails {

    /**
     * Mã hoá at rest (AES-256-GCM). username = email ở hầu hết tài khoản nên
     * phải mã hoá cùng email. Login/tra cứu đi qua {@link #usernameHash} —
     * {@code UserRepository.findByUsername} là default method tự hash, call site
     * không đổi. UNIQUE cũ trên cột này giờ vô hiệu (ciphertext random) — dedupe
     * dựa vào existsBy* + hash, xem {@link com.moovpark.moovparkbackend.utils.IdentityBlindIndex}.
     */
    @Column(columnDefinition = "TEXT", nullable = false)
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String username;

    /** HMAC-SHA256(lowercase username) — NULL = row cũ chưa backfill. */
    @Column(name = "username_hash", length = 64)
    private String usernameHash;

    @Column(nullable = false)
    private String password;

    /** Mã hoá at rest — tra cứu qua {@link #emailHash}. */
    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    @Column(name = "email_hash", length = 64)
    private String emailHash;

    @PrePersist
    @PreUpdate
    void syncIdentityIndex() {
        var index = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (index == null) return; // context chưa lên — backfill runner sẽ vá.
        this.usernameHash = index.hash(username);
        this.emailHash = index.hash(email);
    }

    @Column(name = "full_name", columnDefinition = "VARCHAR(255)")
    private String fullName;

    /**
     * Mã hoá at rest (AES-256-GCM, xem PiiCipher) — không dùng cho tra cứu
     * exact-match ở đâu trong codebase, an toàn để mã hoá.
     */
    @Column(columnDefinition = "TEXT", name = "phone_number")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phoneNumber;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    // Nullable: legacy rows (vd user 11743) có email_confirmed = NULL. Kiểu primitive
    // làm Hibernate ném PropertyAccessException khi load → public tenant 500.
    @Column(name = "email_confirmed")
    @Builder.Default
    private Boolean emailConfirmed = false;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private Set<UserRole> roles = new HashSet<>();

    // --- Spring Security UserDetails ---

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                .collect(Collectors.toSet());
    }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return true; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return Boolean.TRUE.equals(this.isActive); }

    /**
     * Token (access hoặc refresh) có {@code iat} sớm hơn mốc này bị từ chối. Đặt khi đổi/reset mật khẩu hoặc đăng xuất.
     * NULL = chưa từng thu hồi phiên nào.
     */
    @Column(name = "tokens_valid_after")
    private java.time.Instant tokensValidAfter;

    /** Thu hồi mọi token đã phát hành trước thời điểm gọi (token phát hành SAU đó vẫn dùng được). */
    public void revokeIssuedTokens() {
        this.tokensValidAfter = java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
    }
}
