package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.User;
import java.util.Optional;

public interface AuthService {
    
    /**
     * DTO chứa thông tin profile cơ bản để trả về client.
     */
    record AuthProfile(Integer id, String username, String email, String fullName, Integer partnerId, String staffRole, String planName) {}

    record LoginResult(boolean success, String message, String token, String refreshToken, String role, String errorCode, AuthProfile profile) {
        public static LoginResult ok(String token, String refreshToken, String role, AuthProfile profile) {
            return new LoginResult(true, "Login successful", token, refreshToken, role, null, profile);
        }
        public static LoginResult fail(String message) {
            return new LoginResult(false, message, null, null, null, null, null);
        }
        public static LoginResult fail(String message, String errorCode) {
            return new LoginResult(false, message, null, null, null, errorCode, null);
        }
    }

    LoginResult loginForApp(String username, String password, String deviceToken);
    LoginResult loginForWeb(String username, String password);

    /**
     * [ACADEMY] Login cho academy.moovpark.com — MỌI vai trò đều cần vào được
     * (SYSTEM_ADMIN, Staff kể cả Gate Scanner, Partner/Center/Complex, Teacher,
     * Parent). Khác {@link #loginForWeb} ở chỗ không chặn Gate Scanner (kênh
     * admin cố ý chặn vì đó không phải nơi họ làm việc; Academy thì có — họ vẫn
     * cần học) và có thêm nhánh Teacher/Parent (loginForWeb không có, hai role
     * này vốn chỉ đăng nhập qua app mobile).
     */
    LoginResult loginForAcademy(String username, String password);
    
    /** Gửi link đặt lại mật khẩu cho Teacher. Email không tồn tại: im lặng (không lộ tài khoản). */
    void requestTeacherPasswordReset(String email);
    void changePassword(String username, String currentPassword, String newPassword);
    /** Gửi link đặt lại mật khẩu cho Parent. Email không tồn tại: im lặng (không lộ tài khoản). */
    void requestParentPasswordReset(String email);
    /** Đặt mật khẩu mới bằng token từ link; token dùng một lần. false = token sai/hết hạn/đã dùng. */
    boolean resetPasswordWithToken(String token, String newPassword);
    /**
     * Gửi thư mời kích hoạt cho tài khoản web vừa tạo: link đặt mật khẩu một lần (72 giờ), không kèm mật khẩu.
     * Mật khẩu sinh sẵn của user chỉ là chỗ giữ chỗ, không ai biết.
     */
    void sendAccountSetupLink(User user, String role);
    Optional<String> resetPasswordWithLink(String email, String baseUrl);
    boolean confirmResetPassword(String token);
}
