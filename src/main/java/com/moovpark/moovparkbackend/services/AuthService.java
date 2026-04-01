package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AuthResponses.LoginResult;
import java.util.Optional;

public interface AuthService {
    
    record LoginResult(boolean success, String message, String token, String role, String errorCode, Object profile) {
        public static LoginResult ok(String token, String role, Object profile) {
            return new LoginResult(true, "Login successful", token, role, null, profile);
        }
        public static LoginResult fail(String message) {
            return new LoginResult(false, message, null, null, null, null);
        }
        public static LoginResult fail(String message, String errorCode) {
            return new LoginResult(false, message, null, null, errorCode, null);
        }
    }

    LoginResult loginForApp(String username, String password, String deviceToken);
    LoginResult loginForWeb(String username, String password);
    
    void resetTeacherPasswordByEmail(String email);
    void changePassword(String username, String currentPassword, String newPassword);
    void resetParentPasswordByEmail(String email);
    Optional<String> resetPasswordWithLink(String email, String baseUrl);
    boolean confirmResetPassword(String token);
}
