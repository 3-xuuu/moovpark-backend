package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CheckoutResult;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.ExpiringSoon;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.TopUpRange;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.TopUpResult;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.WalletLedgerRow;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.WalletPrices;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.WalletView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.services.payment.PaymentService;
import com.moovpark.moovparkbackend.services.payment.dto.CheckoutReturnTarget;
import com.moovpark.moovparkbackend.services.talentwallet.CreditConversion;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Ví Moov Credits của nhà tuyển dụng Talent Lite: xem số dư / sổ và nạp. Chỉ là lớp mỏng quy đổi sang Credits trên ví Talent hiện
 * có ({@link TalentWalletService}); mọi thay đổi số dư vẫn chỉ đi qua service đó, nạp tiền vẫn đi qua checkout nạp ví chung
 * ({@code PaymentService.initTalentWalletCheckout}) nên giữ nguyên luật cổng của Phase 0 (VNPAY cho VN, PayPal nơi khác, từ chối
 * nếu cổng không thu được loại tiền của ví). Không có rút / hoàn tiền.
 */
@Service
@RequiredArgsConstructor
public class TalentEmployerWalletService {

    private final TalentWalletService wallets;
    private final TalentWalletPolicy policy;
    private final PaymentService paymentService;

    /** Trang ví trên talent: nơi cổng thanh toán đưa người mua quay về. Thêm {@code ?topup=success|failed} khi dựng URL. */
    @Value("${app.talent.employer-wallet-url:${app.talent.url:https://talent.moovpark.com}/employer/wallet}")
    private String walletReturnUrl;

    public WalletView view(Integer partnerId) {
        var snapshot = wallets.snapshot(partnerId);
        var soon = wallets.expiringSoon(partnerId);
        return new WalletView(policy.isEnabled(), snapshot.creditsBalance(),
                soon == null ? null : new ExpiringSoon(soon.credits(), soon.expiresAt()),
                new WalletPrices(policy.priceExtraPostCredits(), policy.priceBoost7dCredits(), policy.priceUnlockContactCredits(), policy.priceHomeSlot7dCredits(), policy.priceBumpCredits()),
                new TopUpRange(policy.minTopUpCredits(), policy.maxTopUpCredits()));
    }

    public Page<WalletLedgerRow> ledger(Integer partnerId, Pageable page) {
        return wallets.creditLedger(partnerId, page).map(r -> new WalletLedgerRow(r.id(), coarseType(r.entryType()),
                r.credits(), r.entryType().name(), r.createdAt(), r.expiresAt()));
    }

    /**
     * Khởi tạo nạp {@code credits} Moov Credits: kiểm khoảng cho phép, đổi ra tiền thật theo loại tiền của ví rồi mở checkout nạp
     * ví chung với URL quay về là trang ví trên talent. Credits chỉ vào ví khi cổng báo đã thanh toán (callback / IPN).
     */
    public TopUpResult topUp(Integer partnerId, int credits, String clientIp) {
        // Cờ pháp lý trước: tắt thì không nhận tiền, kể cả khi số Credits sai khoảng.
        policy.assertTopUpAllowed();
        long min = policy.minTopUpCredits();
        long max = policy.maxTopUpCredits();
        if (credits < min || credits > max) {
            throw new BusinessException("TALENT_WALLET_AMOUNT_OUT_OF_RANGE",
                    "Top-up must be between " + min + " and " + max + " Moov Credits.",
                    Map.of("minCredits", min, "maxCredits", max));
        }
        String currency = wallets.currencyOf(partnerId);
        long money = CreditConversion.toMinor(currency, credits);
        CheckoutResult checkout = paymentService.initTalentWalletCheckout(partnerId, money, null, null, clientIp,
                new CheckoutReturnTarget(withTopUpResult(walletReturnUrl, "success"), withTopUpResult(walletReturnUrl, "failed")));
        return new TopUpResult(checkout.checkoutUrl(), checkout.orderId(), checkout.provider());
    }

    /**
     * Gắn kết quả vào URL quay về để trang ví biết hiện gì (web đọc {@code topup}). PayPal có URL riêng cho thành công và huỷ nên
     * đúng nghĩa; VNPAY chỉ có MỘT URL quay về cho cả thành công lẫn thất bại (mã kết quả nằm ở {@code vnp_ResponseCode}), nên
     * với VNPAY {@code topup=success} chỉ là "khách đã về", số dư thật chỉ tăng khi IPN / callback xác nhận.
     */
    static String withTopUpResult(String url, String result) {
        return url + (url.contains("?") ? "&" : "?") + "topup=" + result;
    }

    private static String coarseType(TalentWalletEntryType type) {
        return switch (type) {
            case TOPUP -> "TOPUP";
            case FEE_REVERSAL -> "REFUND";
            case EXPIRY -> "EXPIRY";
            case FEE, EXTRA_POST, BOOST, UNLOCK_CONTACT, HOME_SLOT, BUMP -> "CHARGE";
        };
    }
}
