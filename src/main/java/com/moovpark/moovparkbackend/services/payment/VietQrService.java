package com.moovpark.moovparkbackend.services.payment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;

/**
 * VietQrService — sinh URL ảnh VietQR ĐỘNG qua Quick Link API công khai của
 * VietQR.io (img.vietqr.io) — KHÔNG cần đăng ký tài khoản/API key. Khác hẳn
 * luồng đối soát tự động (Casso/SePay/PayOS...) vẫn cần vendor + credential
 * riêng — xem {@link BankReconcileProvider}.
 *
 * Spec đã xác minh trực tiếp qua tài liệu chính thức
 * vietqr.io/danh-sach-api/link-tao-ma-nhanh/ (2026-08-16), KHÔNG suy đoán:
 *   https://img.vietqr.io/image/{bankId}-{accountNo}-{template}.png
 *       ?amount={amount}&addInfo={content}&accountName={name}
 *   - bankId: BIN 6 số HOẶC tên viết tắt NAPAS (vd "vietcombank", "MB").
 *   - accountNo: tối đa 19 ký tự alphanumeric.
 *   - addInfo: tối đa 50 ký tự, phải url-encode.
 *   - KHÔNG cần Authorization header.
 *
 * WHY tách khỏi flow xác định Invoice/PaymentIntent?
 * -> Đây CHỈ là utility "vẽ QR", không biết gì về Invoice hay mã đối chiếu là
 *    gì — caller tự quyết định nội dung `addInfo`. Giữ layer này thuần (pure
 *    function, không side-effect) để tái dùng được cho bất kỳ luồng nào cần
 *    hiện QR (học phí, event, top-up...), không khoá cứng vào 1 flow cụ thể.
 *
 * WHY nhận bankId làm tham số thay vì tự suy ra từ BankAccount.bankName?
 * -> BankAccount.bankName hiện là free-text (FE nhập tay, không phải dropdown
 *    chọn từ danh sách ngân hàng chuẩn) — không đủ tin cậy để tự map sang BIN.
 *    Đoán sai ngân hàng ở đây là sinh QR trỏ SAI nơi nhận tiền — hậu quả thật,
 *    không phải lỗi hiển thị. An toàn hơn là bắt caller cung cấp bankId đã xác
 *    thực, method chỉ trả null nếu thiếu chứ không tự suy đoán.
 */
@Service
@Slf4j
public class VietQrService {

    private static final String BASE_URL = "https://img.vietqr.io/image";
    private static final String DEFAULT_TEMPLATE = "compact2";
    private static final int MAX_ADD_INFO_LENGTH = 50;

    /**
     * @param bankId    BIN hoặc tên viết tắt NAPAS của ngân hàng (vd "vietcombank").
     *                  null/blank → trả null (KHÔNG đoán ngân hàng, tránh sinh QR sai).
     * @param accountNo Số tài khoản nhận tiền. null/blank → trả null.
     * @param amount    Số tiền VND (không thập phân). Null hoặc &le;0 → QR không
     *                  khoá số tiền (người chuyển tự nhập) — VietQR hỗ trợ amount optional.
     * @param content   Nội dung chuyển khoản (mã đối chiếu) — bị cắt về tối đa
     *                  50 ký tự (giới hạn cứng addInfo của VietQR).
     * @return URL ảnh QR PNG, hoặc null nếu thiếu bankId/accountNo.
     */
    public String buildQuickLinkUrl(String bankId, String accountNo, BigDecimal amount, String content) {
        if (bankId == null || bankId.isBlank() || accountNo == null || accountNo.isBlank()) {
            log.debug("VietQR: thiếu bankId/accountNo, không sinh QR động (bankId={}, accountNo={})",
                    bankId, accountNo);
            return null;
        }

        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(
                BASE_URL + "/" + bankId.trim() + "-" + accountNo.trim() + "-" + DEFAULT_TEMPLATE + ".png");

        if (amount != null && amount.signum() > 0) {
            builder.queryParam("amount", amount.toBigInteger().toString());
        }
        if (content != null && !content.isBlank()) {
            builder.queryParam("addInfo", truncate(content));
        }
        return builder.build().encode().toUriString();
    }

    private String truncate(String content) {
        return content.length() > MAX_ADD_INFO_LENGTH ? content.substring(0, MAX_ADD_INFO_LENGTH) : content;
    }
}
