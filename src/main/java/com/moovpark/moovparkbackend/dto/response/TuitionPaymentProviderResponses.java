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
     * @param inheritedFromRoot true = chi nhánh này CHƯA tự kết nối, đang dùng
     *                   cổng của trung tâm mẹ ({@code TuitionPaymentGatewayResolver}
     *                   fallback zone→root). Hệ quả tiền: khách trả online thì tiền
     *                   về tài khoản ROOT, trong khi trả chuyển khoản tay lại về STK
     *                   riêng của chi nhánh (nếu có) — 2 đích khác nhau cho cùng 1
     *                   đơn. FE PHẢI hiện rõ điều này, nếu không chi nhánh tưởng
     *                   mình đang tự thu online mà thực tế không phải.
     */
    public record ProviderStatus(
            boolean configured,
            String provider,
            String clientId,
            String webhookUrl,
            boolean inheritedFromRoot
    ) {
        public static ProviderStatus notConfigured(String webhookUrl) {
            return new ProviderStatus(false, null, null, webhookUrl, false);
        }

        /** Chi nhánh chưa tự kết nối nhưng root đã có — thu online vẫn chạy, tiền về root. */
        public static ProviderStatus inherited(String provider, String webhookUrl) {
            return new ProviderStatus(false, provider, null, webhookUrl, true);
        }
    }
}
