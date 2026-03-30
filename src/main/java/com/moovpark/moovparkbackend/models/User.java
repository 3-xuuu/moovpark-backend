package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Entity
@Table(name = "users")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User extends BaseEntity implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(unique = true)
    private String email;

    @Column(name = "full_name")
    private String fullName;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    /**
     * Authorities — sẽ được override bởi JWT claims sau khi token được parse.
     * Trả về ROLE_USER mặc định; role thực được set trong JwtAuthenticationFilter
     * thông qua TokenClaimsBuilder.
     *
     * WHY danh sách authorities rỗng context:
     *   Fine-grained authorization dùng @PreAuthorize với custom claims trong token.
     *   Spring Security roles chỉ là backup.
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // Sẽ được ghi đè bởi custom claims từ JWT
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /** isEnabled() driven by isActive field — disabled users cannot login */
    @Override
    public boolean isEnabled() {
        return Boolean.TRUE.equals(isActive);
    }
}
