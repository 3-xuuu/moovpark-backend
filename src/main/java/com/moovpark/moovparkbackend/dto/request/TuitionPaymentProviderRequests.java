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

    /**
     * Credential Stripe của CHÍNH trung tâm (mô hình direct API key — xem
     * {@code StripeTuitionGateway} javadoc).
     *
     * <p>{@code publishableKey} (pk_...) là định danh công khai, lưu plaintext ở cột
     * {@code client_id} để center tự đối chiếu đúng tài khoản. {@code secretKey}
     * (sk_...) và {@code webhookSecret} (whsec_...) là bí mật tuyệt đối, mã hoá vào
     * {@code credentials_enc} và KHÔNG bao giờ đọc ngược ra cho FE.</p>
     *
     * <p><b>WHY bắt buộc cả webhookSecret ngay từ đầu?</b> Thiếu nó thì mọi webhook
     * Stripe đều không verify được chữ ký, và đơn chỉ còn trông chờ vào job đối soát
     * chạy 10 phút một lần. Cho lưu thiếu = tạo một cấu hình trông như đã xong nhưng
     * thu tiền chậm và khó truy nguyên.</p>
     */
    public record SaveStripeRequest(
            @NotBlank(message = "publishableKey is required") String publishableKey,
            @NotBlank(message = "secretKey is required") String secretKey,
            @NotBlank(message = "webhookSecret is required") String webhookSecret
    ) {}
}
