package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Request cho luồng center tự kết nối vendor thu học phí (PayOS trước). */
public class TuitionPaymentProviderRequests {

    /** 3 credential lấy từ my.payos.vn — client_id không nhạy cảm bằng 2 field còn lại. */
    public record SavePayOsRequest(
            @NotBlank(message = "clientId is required") String clientId,
            @NotBlank(message = "apiKey is required") String apiKey,
            @NotBlank(message = "checksumKey is required") String checksumKey
    ) {}

    /**
     * 2 credential VNPAY cấp cho merchant của CENTER (không phải của MoovPark).
     *
     * <p>{@code tmnCode} là mã website merchant — công khai, đi kèm mọi request và
     * lưu plaintext ở cột {@code client_id}. {@code hashSecret} là khoá ký HMAC —
     * bí mật tuyệt đối, mã hoá vào {@code credentials_enc} và không bao giờ đọc
     * ngược ra cho FE.</p>
     */
    public record SaveVnPayRequest(
            @NotBlank(message = "tmnCode is required") String tmnCode,
            @NotBlank(message = "hashSecret is required") String hashSecret
    ) {}
}
