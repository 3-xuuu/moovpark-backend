package com.moovpark.moovparkbackend.dto.response;

public class TuitionPaymentProviderResponses {

    /**
     * @param configured true = center đã kết nối 1 vendor.
     * @param provider   null nếu chưa cấu hình.
     * @param clientId   trả NGUYÊN (không nhạy cảm, xem migration V20260816_02)
     *                   để center tự đối chiếu đúng tài khoản đã lưu.
     *                   apiKey/checksumKey KHÔNG BAO GIỜ trả ra — chỉ ghi lúc save.
     * @param webhookUrl URL center cần dán vào dashboard vendor (my.payos.vn) —
     *                   LUÔN có giá trị (kể cả chưa configured), vì center cần
     *                   biết URL này để làm bước tiếp theo TRƯỚC khi lưu xong.
     *                   Server tự dựng (partnerId đã resolve đúng phía server) —
     *                   KHÔNG để FE tự đoán từ JWT, tránh dựng sai partnerId.
     */
    public record ProviderStatus(
            boolean configured,
            String provider,
            String clientId,
            String webhookUrl
    ) {
        public static ProviderStatus notConfigured(String webhookUrl) {
            return new ProviderStatus(false, null, null, webhookUrl);
        }
    }
}
