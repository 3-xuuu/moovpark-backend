package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cấu hình và cầu chì pháp lý của ví phí Talent. Ví nạp trước, không hoàn tiền — cùng loại rủi ro với ví điểm (audit A12-01,
 * xem {@code PointWalletLegalGate}; docs/TALENT_CREDITS_TRD_REVIEW.md mục 8): chưa có ý kiến luật sư thì production KHÔNG nhận
 * tiền nạp. Đặt {@code app.talent-wallet.enabled=true} (env {@code APP_TALENT_WALLET_ENABLED}) chỉ sau khi có kết luận.
 *
 * <p>Cờ tắt thì cả ví lẫn khoá dịch vụ tắt theo: {@code TalentWalletGuard} không chặn giao gia sư (Hired), job tính phí không
 * chạy. Không thể vừa không cho nạp vừa chặn trung tâm vì hết số dư.</p>
 */
@Component
public class TalentWalletPolicy {

    @Value("${app.talent-wallet.enabled:false}")
    private boolean enabled;

    /** Phiên bản điều khoản nạp ví đang áp dụng; chụp vào từng lần nạp. */
    @Value("${app.talent-wallet.terms-version:2026-10-22}")
    private String termsVersion;

    /** Mức phí khi admin MoovPark chưa đặt mức nào (basis point, 500 = 5%). Mức thật lấy qua TalentFeeRateService. */
    @Value("${app.talent-wallet.fee-rate-bps:500}")
    private int feeRateBps;

    /**
     * Số tháng tính phí kể từ ngày giao lớp; 0 = tính suốt thời gian hợp tác. Mặc định 12: đủ cho giai đoạn gia sư do Talent giới thiệu,
     * dài hơn thì trung tâm thấy như phí vĩnh viễn. Chỉ áp cho placement tạo SAU khi đổi (đã ghi vào {@code valid_to}).
     */
    @Value("${app.talent-wallet.fee-months:12}")
    private int feeMonths;

    @Value("${app.talent-wallet.topup-min-vnd:200000}")
    private long topUpMinVnd;
    @Value("${app.talent-wallet.topup-max-vnd:10000000}")
    private long topUpMaxVnd;
    @Value("${app.talent-wallet.topup-min-usd-cents:1000}")
    private long topUpMinUsdCents;
    @Value("${app.talent-wallet.topup-max-usd-cents:50000}")
    private long topUpMaxUsdCents;

    /**
     * Dưới ngưỡng này thì nhắc nạp thêm (đơn vị nhỏ nhất): khoảng 10 buổi ở mức giá 200.000đ. Phải nhỏ hơn mức nạp tối thiểu để
     * vừa nạp xong là hết nhắc.
     */
    @Value("${app.talent-wallet.low-balance-vnd:100000}")
    private long lowBalanceVnd;
    @Value("${app.talent-wallet.low-balance-usd-cents:500}")
    private long lowBalanceUsdCents;

    public boolean isEnabled() {
        return enabled;
    }

    public void assertTopUpAllowed() {
        if (!enabled) {
            throw new BusinessException("TALENT_WALLET_LEGAL_HOLD",
                    "Center Credit Wallet top-ups are paused until the wallet terms are legally reviewed.");
        }
    }

    public String currentTermsVersion() {
        return termsVersion;
    }

    public int defaultFeeRateBps() {
        return feeRateBps;
    }

    public int feeMonths() {
        return feeMonths;
    }

    public long minTopUp(String currency) {
        return "VND".equals(currency) ? topUpMinVnd : topUpMinUsdCents;
    }

    public long maxTopUp(String currency) {
        return "VND".equals(currency) ? topUpMaxVnd : topUpMaxUsdCents;
    }

    public long lowBalanceThreshold(String currency) {
        return "VND".equals(currency) ? lowBalanceVnd : lowBalanceUsdCents;
    }
}
