package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cầu chì pháp lý của ví điểm (audit A12-01). Điểm nạp có giá trị tiền, không hoàn lại và dùng được ở nhiều đơn vị bán — ranh
 * giới "thẻ trả trước khép kín" so với trung gian thanh toán (NĐ 52/2024) và điều khoản không hoàn tiền (Luật BVQLNTD 2023) chưa
 * có ý kiến luật sư. Trong lúc chờ, môi trường production KHÔNG nhận tiền của khách vào ví: đặt
 * {@code app.points.customer-funds-enabled=true} (env {@code APP_POINTS_CUSTOMER_FUNDS_ENABLED}) chỉ sau khi có kết luận.
 *
 * <p>Chỉ chặn đường tiền của khách VÀO ví (nạp app, nạp quầy, quy đổi học phí rút lớp). Điểm thưởng, tiêu điểm đã có và đóng ví
 * hoàn điểm chưa tiêu không đi qua đây — khách đã nạp trước đó không bị kẹt tiền.</p>
 */
@Component
public class PointWalletLegalGate {

    @Value("${app.points.customer-funds-enabled:false}")
    private boolean customerFundsEnabled;

    /** Phiên bản điều khoản ví đang áp dụng; chụp vào từng lần nạp để biết khách đã nạp theo bản nào. */
    @Value("${app.points.terms-version:2026-10-19}")
    private String termsVersion;

    public void assertCustomerFundsAllowed() {
        if (!customerFundsEnabled) {
            throw new BusinessException("POINT_LEGAL_HOLD",
                    "Points top-ups are paused until the wallet terms are legally reviewed.");
        }
    }

    public String currentTermsVersion() {
        return termsVersion;
    }
}
