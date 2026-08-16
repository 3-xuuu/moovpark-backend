package com.moovpark.moovparkbackend.services.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * BankReconcileProvider — capability "đọc biến động số dư" từ dịch vụ tổng hợp
 * ngân hàng bên thứ 3 (Casso / SePay / PayOS...). KHÔNG PHẢI {@link PaymentGateway}.
 *
 * WHY interface RIÊNG, không dùng chung PaymentGateway?
 * -> PaymentGateway giả định 1 luồng cố định: tạo checkout URL → user trả trên
 *    gateway → gateway gọi callback (xem PaymentGateway javadoc, lifecycle 4
 *    bước). VietQR/chuyển khoản ngân hàng KHÔNG có bước "tạo checkout" hay
 *    "redirect" — QR chỉ là ảnh trỏ thẳng vào STK có sẵn của center (xem
 *    {@link VietQrService}), tiền đi thẳng ngân hàng, dịch vụ vendor chỉ ĐỌC
 *    LẠI biến động số dư sau đó qua webhook. Nhét chung 1 interface sẽ ép
 *    PaymentGateway có method vô nghĩa cho luồng này (createCheckout trả về
 *    cái gì khi không có checkout?) — vi phạm Interface Segregation, đúng lý
 *    do PaymentGateway/TransactionQueryable tách nhau ở luồng subscription.
 *
 * WHY chưa có implementation nào?
 * -> Casso/SePay/PayOS mỗi bên 1 format webhook + auth khác nhau, cần tài
 *    khoản + API key THẬT của vendor đã chọn mới viết + verify được adapter cụ
 *    thể. Interface này chốt HỢP ĐỒNG (contract) trước — phần chọn vendor +
 *    viết adapter (vd `CassoReconcileProvider implements BankReconcileProvider`)
 *    làm sau, không chặn nhau. Khi có adapter, đăng ký thêm 1 @Component là đủ,
 *    không sửa code gọi nó (mirror PaymentGatewayResolver pattern).
 *
 * WHY chưa có resolver/controller gọi tới interface này?
 * -> Còn phụ thuộc 1 quyết định sản phẩm chưa chốt: khi webhook khớp được 1
 *    giao dịch với 1 khoản chờ thu, hệ thống tự động xác nhận luôn (bỏ qua
 *    bước staff xem + upload chứng từ hiện tại) hay chỉ ĐIỀN SẴN cho staff bấm
 *    xác nhận? 2 câu trả lời ra 2 hình dạng entity "khoản chờ thu" khác nhau —
 *    dựng nhầm sẽ phải viết lại. Cố tình để ngỏ, không đoán.
 */
public interface BankReconcileProvider {

    /** Định danh vendor cụ thể — dùng khi có nhiều adapter đăng ký cùng lúc (đa vendor). */
    String vendorName();

    /**
     * Verify webhook đến thật sự từ vendor (chữ ký/token riêng từng bên) rồi
     * parse thành danh sách giao dịch đã normalize.
     *
     * WHY trả List thay vì 1 transaction?
     * -> Vendor có thể báo NHIỀU giao dịch trong 1 lần gọi webhook (batch) —
     *    interface không nên giả định trước hành vi của vendor sẽ chọn.
     *
     * @param rawPayload JSON body thô từ webhook (chưa parse)
     * @param signature  Header chữ ký/token vendor gửi kèm (null nếu vendor không dùng)
     * @return danh sách giao dịch hợp lệ đã verify; rỗng nếu payload không hợp lệ/không
     *         verify được chữ ký (KHÔNG throw — cùng nguyên tắc với PaymentGateway:
     *         webhook endpoint phải luôn trả 200 cho vendor, tránh bị retry vô ích)
     */
    List<BankTransaction> parseWebhook(String rawPayload, String signature);

    /**
     * 1 giao dịch tiền VÀO tài khoản đã normalize cross-vendor.
     *
     * @param referenceCode nội dung chuyển khoản RAW (chưa tách mã đối chiếu) —
     *                       caller tự tách theo quy ước riêng của từng luồng
     *                       (học phí, event, top-up...) vì mỗi luồng có thể đặt
     *                       mã khác nhau; interface này không áp đặt format.
     */
    record BankTransaction(
            String bankTransactionId,
            String accountNumber,
            BigDecimal amount,
            String referenceCode,
            LocalDateTime transactionTime
    ) {}
}
