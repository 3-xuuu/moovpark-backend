package com.moovpark.moovparkbackend.services.payment;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TuitionReferenceCode — sinh mã đối chiếu NGẮN, DUY NHẤT dùng làm nội dung
 * (addInfo) QR học phí, và đọc ngược từ nội dung chuyển khoản thô để webhook
 * đối soát khớp về đúng RegistrationRequest.
 *
 * WHY derive từ registrationRequestId thay vì random + lưu cột mới?
 * -> Mã phải tái tạo được 2 chiều (id → code, code → id) mà KHÔNG cần thêm cột
 *    DB hay migration nào — id đã là khoá duy nhất sẵn có. Random code cần 1
 *    cột lưu + 1 index tra ngược, phức tạp hơn không cần thiết cho nhu cầu này.
 *
 * WHY prefix "HP" (viết tắt Học Phí)?
 * -> Phân biệt bằng mắt với các mã đối chiếu khác (SUB/TOP/STU của
 *    subscription — xem PaymentServiceImpl.generateOrderId) nếu sau này chung
 *    1 luồng đối soát ngân hàng.
 *
 * WHY match bằng regex tìm-trong-chuỗi, KHÔNG equals tuyệt đối?
 * -> Ngân hàng/app chuyển khoản có thể chèn thêm text (tên người gửi, ghi chú
 *    tự động, dấu cách thừa...) trước/sau nội dung user nhập — KHÔNG đảm bảo
 *    addInfo về nguyên vẹn. extractRegistrationRequestId quét tìm pattern
 *    "HP" + số bất kỳ đâu trong chuỗi, không đòi khớp tuyệt đối cả chuỗi.
 *
 * WHY class này CHƯA được gọi ở đâu?
 * -> Đây là 1 miếng ghép hạ tầng (Phase 4 tăng dần) — chưa có webhook vendor
 *    thật để nối vào, và entity "khoản chờ thu" dùng mã này vẫn đang chờ thiết
 *    kế cùng lúc với việc chọn vendor (tránh dựng nhầm schema phải viết lại).
 *    Xem docs/PAYMENT_PLAN.md §6.
 */
public final class TuitionReferenceCode {

    private static final String PREFIX = "HP";
    private static final Pattern EXTRACT_PATTERN = Pattern.compile(PREFIX + "(\\d+)");

    private TuitionReferenceCode() {}

    public static String forRegistrationRequest(Integer registrationRequestId) {
        if (registrationRequestId == null) {
            throw new IllegalArgumentException("registrationRequestId không được null");
        }
        return PREFIX + registrationRequestId;
    }

    /**
     * Quét 1 chuỗi nội dung chuyển khoản (thô, có thể lẫn text khác) tìm mã đối
     * chiếu HỢP LỆ ĐẦU TIÊN → registrationRequestId.
     *
     * @return null nếu không tìm thấy mã nào — caller (webhook handler tương
     *         lai) phải coi đây là "chưa khớp được", đưa sang hàng chờ staff xử
     *         lý tay, KHÔNG được suy đoán/ghép tạm.
     */
    public static Integer extractRegistrationRequestId(String rawContent) {
        if (rawContent == null) return null;
        Matcher matcher = EXTRACT_PATTERN.matcher(rawContent.toUpperCase());
        if (!matcher.find()) return null;
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
