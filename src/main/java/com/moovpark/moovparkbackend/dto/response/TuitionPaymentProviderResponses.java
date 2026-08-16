package com.moovpark.moovparkbackend.dto.response;

public class TuitionPaymentProviderResponses {

    /**
     * @param configured true = center đã kết nối 1 vendor.
     * @param provider   null nếu chưa cấu hình.
     * @param clientId   trả NGUYÊN (không nhạy cảm, xem migration V20260816_02)
     *                   để center tự đối chiếu đúng tài khoản đã lưu.
     *                   apiKey/checksumKey KHÔNG BAO GIỜ trả ra — chỉ ghi lúc save.
     */
    public record ProviderStatus(
            boolean configured,
            String provider,
            String clientId
    ) {
        public static ProviderStatus notConfigured() {
            return new ProviderStatus(false, null, null);
        }
    }
}
