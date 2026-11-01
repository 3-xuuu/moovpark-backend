package com.moovpark.moovparkbackend.integration.zalo;

import java.time.Instant;

/** Đổi refresh token lấy cặp token mới của OA. Tách ra để test token service không cần gọi mạng. */
public interface ZaloOAuthClient {

    record Tokens(String accessToken, String refreshToken, Instant accessExpiresAt, Instant refreshExpiresAt) {}

    /** @throws ZaloGatewayException {@code retryable=false} nếu Zalo từ chối refresh token (hết hạn, đã bị thay, bị thu hồi) */
    Tokens refresh(String refreshToken);
}
