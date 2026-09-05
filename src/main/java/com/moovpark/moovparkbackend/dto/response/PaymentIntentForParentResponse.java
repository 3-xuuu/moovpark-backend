package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 1 khoản học phí đang chờ phụ huynh thanh toán — cho màn "Học phí" trên app.
 * Chỉ liệt kê intent còn PENDING (đã PAID/CANCELLED thì không hiện — đã xong
 * hoặc đã huỷ, xem RegistrationService.getPendingPaymentIntentsForParent).
 *
 * @param intentId    TuitionPaymentIntent.id — dùng để mở lại đúng checkoutUrl.
 * @param studentId   Con nào — app cần phân biệt khi 1 phụ huynh nhiều con.
 * @param studentName Snapshot tên lúc trả (join sẵn phía server, tránh N+1 ở FE).
 * @param className   Tên lớp đăng ký.
 * @param amount      Số tiền phải trả (VND nguyên — xem TuitionPaymentIntent).
 * @param checkoutUrl Trang thanh toán PayOS/VNPAY-hosted — app mở bằng browser hệ thống.
 * @param createdAt   Lúc staff tạo link — app sort mới nhất lên đầu.
 */
public record PaymentIntentForParentResponse(
        Long intentId,
        Integer studentId,
        String studentName,
        String className,
        BigDecimal amount,
        String checkoutUrl,
        LocalDateTime createdAt
) {}
