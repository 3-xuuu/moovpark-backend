package com.moovpark.moovparkbackend.models.enums;

/**
 * InvoicePaymentMethod — tiền vào bằng đường nào (cột {@code invoices.payment_method},
 * docs/COLLECTION_HUB_PLAN.md đợt A).
 *
 * <p>Online = tên vendor, trùng {@code Invoice.paymentProvider}. Giữ cả 2 cột vì
 * {@code paymentProvider} là contract cũ của luồng webhook (String tự do); cột này
 * là enum đóng để UI/lọc/báo cáo không phải so chuỗi.</p>
 *
 * <p>{@link #fromProvider} map vendor → method cho các write-site online; vendor lạ
 * (SEPAY/CASSO chưa có gateway) trả null thay vì throw — không để một tên vendor
 * chưa map làm hỏng việc ghi nhận tiền đã về.</p>
 */
public enum InvoicePaymentMethod {
    /** Chuyển khoản ngân hàng — staff đối chiếu sao kê hoặc PH nộp ảnh. */
    BANK_TRANSFER,
    /** Tiền mặt tại quầy — không có STK nhận, ảnh biên lai optional. */
    CASH,
    PAYOS,
    VNPAY,
    STRIPE,
    /**
     * Trả bằng điểm nạp của ví điểm (W6: nạp buổi MoovPass). Tiền thật đã vào lúc khách nạp điểm (chứng từ thu
     * riêng); chứng từ này là lúc tiền trả trước thành doanh thu.
     */
    POINTS,
    /** Existing tuition liability applied; no new cash received. */
    TUITION_CREDIT;

    /** Tên vendor cổng (PayOS/VNPAY/Stripe, không phân biệt hoa thường) → method. */
    public static InvoicePaymentMethod fromProvider(String provider) {
        if (provider == null || provider.isBlank()) return null;
        return switch (provider.trim().toUpperCase()) {
            case "PAYOS" -> PAYOS;
            case "VNPAY" -> VNPAY;
            case "STRIPE" -> STRIPE;
            default -> null;
        };
    }

    /** Chuyển khoản hay tiền mặt — 2 đường "tay" mà staff/PH tự khai chứng cứ. */
    public boolean isManual() {
        return this == BANK_TRANSFER || this == CASH;
    }
}
