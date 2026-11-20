package com.moovpark.moovparkbackend.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Người đăng nhập khu nhà tuyển dụng Talent Lite (/api/talent/employer/**).
 *
 * <p>WHY subject có tiền tố {@link #SUBJECT_PREFIX}: JWT của ứng viên (TALENT) dùng email trần làm subject. Cùng một
 * email có thể vừa là ứng viên vừa là nhà tuyển dụng; tiền tố làm hai loại token không bao giờ tra ra nhau — token ứng
 * viên gửi vào chain nhà tuyển dụng (và ngược lại) không tìm thấy chủ token nên bị 401. Chain chính (bảng users) cũng
 * không có username nào mang tiền tố này, nên token Lite không qua được /api/partner/** hay /admin.</p>
 */
public record TalentEmployerPrincipal(String subject, Integer partnerId, String email, boolean active) implements UserDetails {

    public static final String SUBJECT_PREFIX = "talent-employer:";
    public static final String ROLE = "TALENT_EMPLOYER";

    public static String subjectOf(String email) {
        return SUBJECT_PREFIX + email;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + ROLE));
    }

    /** Không có mật khẩu: đăng nhập bằng OTP email, filter chỉ so subject của JWT. */
    @Override
    public String getPassword() {
        return "N/A";
    }

    @Override
    public String getUsername() {
        return subject;
    }

    /** Tổ chức bị khoá (status khác ACTIVATE) thì JwtAuthenticationFilter trả 401 "Account has been deactivated." */
    @Override
    public boolean isEnabled() {
        return active;
    }
}
