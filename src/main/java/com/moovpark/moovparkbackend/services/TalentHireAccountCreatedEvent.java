package com.moovpark.moovparkbackend.services;

/**
 * Hire qua Talent vừa tạo tài khoản đăng nhập cho ứng viên (hoặc nâng cấp Lite lên MoovOS vừa tạo chủ sở hữu, role CENTER).
 * Listener gửi thư cấp tài khoản AFTER_COMMIT (JobApplicationEmailListener), để hire / nâng cấp bị rollback thì không có thư
 * mật khẩu nào đi ra.
 *
 * <p>Mang mật khẩu thô vì không đọc lại được từ DB (chỉ lưu hash); event chỉ sống trong bộ nhớ của tiến trình,
 * mirror {@code ParentActivationIssuedEvent} mang mã kích hoạt thô.</p>
 */
public record TalentHireAccountCreatedEvent(String toEmail, String username, String rawPassword, String role) {

    /** Không in mật khẩu vào log nếu event bị log ở đâu đó. */
    @Override
    public String toString() {
        return "TalentHireAccountCreatedEvent[username=" + username + ", role=" + role + "]";
    }
}
