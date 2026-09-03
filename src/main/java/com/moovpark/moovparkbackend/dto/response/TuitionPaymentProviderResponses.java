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
            boolean inheritedFromRoot,
            /**
             * URL webhook của TỪNG vendor, keyed theo tên provider ("PAYOS", "VNPAY").
             *
             * <p><b>WHY cần map, trong khi đã có {@code webhookUrl}?</b> Mỗi vendor có
             * đường webhook riêng và center phải dán URL vào dashboard vendor TRƯỚC khi
             * bấm lưu credential. Lúc đó hệ thống chưa biết họ sẽ chọn vendor nào, nên
             * một URL đơn lẻ không đủ — form chọn vendor cần hiện đúng URL tương ứng
             * ngay khi người dùng đổi lựa chọn.</p>
             *
             * <p>{@code webhookUrl} giữ nguyên ý nghĩa cũ (URL của vendor ĐANG dùng, mặc
             * định PayOS khi chưa cấu hình) để không phá client cũ.</p>
             */
            java.util.Map<String, String> webhookUrls
    ) {
        public static ProviderStatus notConfigured(String webhookUrl, java.util.Map<String, String> webhookUrls) {
            return new ProviderStatus(false, null, null, webhookUrl, false, webhookUrls);
        }

        /** Chi nhánh chưa tự kết nối nhưng root đã có — thu online vẫn chạy, tiền về root. */
        public static ProviderStatus inherited(String provider, String webhookUrl,
                                               java.util.Map<String, String> webhookUrls) {
            return new ProviderStatus(false, provider, null, webhookUrl, true, webhookUrls);
        }
    }
}
