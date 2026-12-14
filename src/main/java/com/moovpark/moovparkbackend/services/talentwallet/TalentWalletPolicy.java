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

    // ─── Giá Lite theo Credits (TALENT_PLAN "Giá Lite"); quy ra tiền thật bằng CreditConversion theo loại tiền của ví ───
    @Value("${app.talent-wallet.price-extra-post-credits:50}")
    private long priceExtraPostCredits;
    @Value("${app.talent-wallet.price-boost-7d-credits:100}")
    private long priceBoost7dCredits;
    /** "Lên trang chủ" 7 ngày, đã gồm Đẩy top (D1). */
    @Value("${app.talent-wallet.price-home-slot-7d-credits:300}")
    private long priceHomeSlot7dCredits;
    /** "Làm mới tin": rẻ hơn Đẩy top, tối đa 1 lần mỗi tin mỗi ngày. */
    @Value("${app.talent-wallet.price-bump-credits:20}")
    private long priceBumpCredits;
    @Value("${app.talent-wallet.price-unlock-contact-credits:20}")
    private long priceUnlockContactCredits;

    /** Mức nạp của Lite tính bằng Credits (200–10.000 = 200.000–10.000.000 đ = 10–500 USD). */
    @Value("${app.talent-wallet.topup-min-credits:200}")
    private long topUpMinCredits;
    @Value("${app.talent-wallet.topup-max-credits:10000}")
    private long topUpMaxCredits;

    /** Credits hết hạn sau ngần này tháng kể từ ngày mua. */
    @Value("${app.talent-wallet.credit-expiry-months:12}")
    private int creditExpiryMonths;

    /** Hoàn tiền về lô đã hết hạn thì lô mới sống thêm ngần này ngày, để khoản hoàn không bốc hơi ngay ở lần quét kế. */
    @Value("${app.talent-wallet.refund-grace-days:30}")
    private int refundGraceDays;

    /** "Sắp hết hạn" ở màn Lite: lô hết hạn trong ngần này ngày. */
    @Value("${app.talent-wallet.expiring-soon-days:30}")
    private int expiringSoonDays;

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Cờ pháp lý cho MỌI khoản trừ trả phí của Lite (tin thêm, đẩy tin, mở liên hệ). Cờ tắt thì Lite chỉ có hạn mức miễn phí và
     * trả đúng mã lỗi của ví đang tắt như lúc nạp.
     */
    public void assertSpendAllowed() {
        if (!enabled) {
            throw new BusinessException("TALENT_WALLET_LEGAL_HOLD",
                    "Moov Credits are paused until the wallet terms are legally reviewed.");
        }
    }

    public long priceExtraPostCredits() {
        return priceExtraPostCredits;
    }

    public long priceBumpCredits() {
        return priceBumpCredits;
    }

    public long priceHomeSlot7dCredits() {
        return priceHomeSlot7dCredits;
    }

    public long priceBoost7dCredits() {
        return priceBoost7dCredits;
    }

    public long priceUnlockContactCredits() {
        return priceUnlockContactCredits;
    }

    public long minTopUpCredits() {
        return topUpMinCredits;
    }

    public long maxTopUpCredits() {
        return topUpMaxCredits;
    }

    public int creditExpiryMonths() {
        return creditExpiryMonths;
    }

    public int refundGraceDays() {
        return refundGraceDays;
    }

    public int expiringSoonDays() {
        return expiringSoonDays;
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
