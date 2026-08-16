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
}
