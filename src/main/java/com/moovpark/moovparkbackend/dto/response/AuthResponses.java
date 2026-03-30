package com.moovpark.moovparkbackend.dto.response;

/**
 * AuthResponse DTOs (Java 21 Records).
 */
public class AuthResponses {

    public record LoginResult(
            boolean success,
            String message,
            String token,
            String refreshToken,
            String role,
            Integer partnerId,
            Integer centerId,
            String fullName,
            String username,
            Long expiresAt
    ) {
        public static LoginResult ok(String role, Integer partnerId, Integer centerId, String fullName, String username) {
            return new LoginResult(true, "Login successful.", null, null, role, partnerId, centerId, fullName, username, null);
        }

        public static LoginResult fail(String message) {
            return new LoginResult(false, message, null, null, null, null, null, null, null, null);
        }
    }
}
