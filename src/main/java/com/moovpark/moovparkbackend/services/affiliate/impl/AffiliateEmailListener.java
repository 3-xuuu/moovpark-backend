package com.moovpark.moovparkbackend.services.affiliate.impl;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.AffiliatePayout;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.AffiliatePayoutRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateAccountDecidedEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateCommissionApprovedEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliatePayoutPaidEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateReferralCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Email báo đối tác affiliate — hoa hồng được duyệt / đã chi tiền.
 *
 * WHY @TransactionalEventListener(AFTER_COMMIT) + @Async — mirror SubscriptionPaidEmailListener?
 * -> Cùng lý do hệt: event publish TRONG transaction của controller (approveCommission/
 *    markPayoutPaid). Gửi mail trước khi commit mà tx sau đó rollback → báo tin giả.
 *    @Async để không chặn response admin.
 *
 * WHY chỉ bilingual vi/en (không dùng SubscriptionEmailI18n 6-ngôn-ngữ đầy đủ)?
 * -> Cắt phạm vi có chủ đích: đối tác affiliate hiện tại 100% là Partner nội bộ hệ
 *    thống (referrerType=PARTNER), MoovPark VN-first. Mở rộng 6-ngôn-ngữ khi có nhu
 *    cầu thật (đối tác quốc tế) — không xây trước cho use-case chưa tồn tại.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AffiliateEmailListener {

    private final AffiliateCommissionRepository commissionRepository;
    private final AffiliatePayoutRepository payoutRepository;
    private final AffiliateAccountRepository accountRepository;
    private final AffiliateReferralRepository referralRepository;
    private final PartnerRepository partnerRepository;
    private final InvestmentRepository investmentRepository;
    private final EmailService emailService;

    /** Base URL web chính — dựng link giới thiệu + link đăng nhập trong mail. */
    @org.springframework.beans.factory.annotation.Value("${app.affiliate.site-url:https://moovpark.com}")
    private String siteUrl;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onCommissionApproved(AffiliateCommissionApprovedEvent event) {
        AffiliateCommission commission = commissionRepository.findById(event.commissionId()).orElse(null);
        if (commission == null) return;
        AffiliateAccount affiliate = accountRepository.findById(commission.getAffiliateId()).orElse(null);
        String recipient = resolveEmail(affiliate);
        if (recipient == null) return;

        boolean vi = resolveVietnamese(affiliate);
        String amount = formatAmount(commission.getCommissionAmount(), commission.getCurrency());
        String subject = vi ? "Hoa hồng đã được duyệt — MoovPark Affiliate" : "Commission approved — MoovPark Affiliate";
        String body = vi
                ? "Xin chào %s,<br><br>Hoa hồng <b>%s</b> của bạn (mã %s) đã được duyệt và đang chờ chi trả kỳ tới."
                        .formatted(affiliate.getDisplayName(), amount, affiliate.getCode())
                : "Hi %s,<br><br>Your commission of <b>%s</b> (code %s) has been approved and is pending payout."
                        .formatted(affiliate.getDisplayName(), amount, affiliate.getCode());

        emailService.sendEmail(recipient, subject, wrapHtml(body));
        log.info("Affiliate commission-approved email queued: commissionId={}, to={}", event.commissionId(), recipient);
    }

    /**
     * Báo KOL "có khách mới" NGAY khi 1 người được gắn (attribute) với mã của họ —
     * KHÔNG đợi tới lúc khách trả tiền + admin duyệt commission (có thể vài tháng
     * sau). Đây là tín hiệu sớm nhất affiliate có thể nhận được rằng link/mã của
     * họ đang có tác dụng.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onReferralCreated(AffiliateReferralCreatedEvent event) {
        AffiliateReferral referral = referralRepository.findById(event.referralId()).orElse(null);
        if (referral == null) return;
        AffiliateAccount affiliate = accountRepository.findById(referral.getAffiliateId()).orElse(null);
        String recipient = resolveEmail(affiliate);
        if (recipient == null) return;

        boolean vi = resolveVietnamese(affiliate);
        String referredName = resolveReferredName(referral);
        String subject = vi ? "Có khách mới đăng ký qua mã của bạn — MoovPark Affiliate"
                            : "New referral signed up — MoovPark Affiliate";
        String body = vi
                ? ("Xin chào %s,<br><br><b>%s</b> vừa đăng ký qua mã giới thiệu <b>%s</b> của bạn. "
                        + "Hoa hồng sẽ được ghi nhận khi họ nâng cấp gói trả phí.")
                        .formatted(affiliate.getDisplayName(), referredName, affiliate.getCode())
                : ("Hi %s,<br><br><b>%s</b> just signed up through your referral code <b>%s</b>. "
                        + "Commission will be recorded once they upgrade to a paid plan.")
                        .formatted(affiliate.getDisplayName(), referredName, affiliate.getCode());

        emailService.sendEmail(recipient, subject, wrapHtml(body));
        log.info("Affiliate referral-created email queued: referralId={}, to={}", event.referralId(), recipient);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onPayoutPaid(AffiliatePayoutPaidEvent event) {
        AffiliatePayout payout = payoutRepository.findById(event.payoutId()).orElse(null);
        if (payout == null) return;
        AffiliateAccount affiliate = accountRepository.findById(payout.getAffiliateId()).orElse(null);
        String recipient = resolveEmail(affiliate);
        if (recipient == null) return;

        boolean vi = resolveVietnamese(affiliate);
        String amount = formatAmount(payout.getTotalAmount(), payout.getCurrency());
        String subject = vi ? "Đã chuyển tiền hoa hồng — MoovPark Affiliate" : "Commission payout sent — MoovPark Affiliate";
        String body = vi
                ? "Xin chào %s,<br><br>MoovPark đã chuyển <b>%s</b> vào tài khoản của bạn (mã %s). Cảm ơn bạn đã đồng hành!"
                        .formatted(affiliate.getDisplayName(), amount, affiliate.getCode())
                : "Hi %s,<br><br>MoovPark has sent <b>%s</b> to your account (code %s). Thank you for partnering with us!"
                        .formatted(affiliate.getDisplayName(), amount, affiliate.getCode());

        emailService.sendEmail(recipient, subject, wrapHtml(body));
        log.info("Affiliate payout-paid email queued: payoutId={}, to={}", event.payoutId(), recipient);
    }

    /**
     * Hồ sơ KOL tự đăng ký được duyệt / từ chối.
     *
     * <p>Mail duyệt mang <b>mã giới thiệu + link đăng nhập + mật khẩu</b> — đây là
     * lần DUY NHẤT mật khẩu thô tồn tại (DB chỉ giữ BCrypt hash). Không gửi được
     * mail = KOL phải dùng "quên mật khẩu" để lấy lại.</p>
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onAccountDecided(AffiliateAccountDecidedEvent event) {
        AffiliateAccount affiliate = accountRepository.findById(event.accountId()).orElse(null);
        String recipient = resolveEmail(affiliate);
        if (recipient == null) return;

        boolean vi = resolveVietnamese(affiliate);
        String subject;
        String body;

        if (event.approved()) {
            subject = vi ? "Hồ sơ đối tác đã được duyệt — MoovPark Affiliate"
                         : "Your affiliate application is approved — MoovPark";
            body = vi
                    ? ("Xin chào %s,<br><br>Hồ sơ đối tác giới thiệu của bạn đã được duyệt.<br><br>"
                       + "<b>Mã giới thiệu của bạn: %s</b><br>"
                       + "Link giới thiệu: %s/r/%s<br><br>"
                       + "Đăng nhập tại %s/affiliate<br>Email: %s<br>Mật khẩu: <b>%s</b><br><br>"
                       + "Đổi mật khẩu sau lần đăng nhập đầu tiên.")
                            .formatted(affiliate.getDisplayName(), affiliate.getCode(),
                                    siteUrl, affiliate.getCode(), siteUrl, recipient, event.rawPassword())
                    : ("Hi %s,<br><br>Your affiliate application has been approved.<br><br>"
                       + "<b>Your referral code: %s</b><br>"
                       + "Referral link: %s/r/%s<br><br>"
                       + "Sign in at %s/affiliate<br>Email: %s<br>Password: <b>%s</b><br><br>"
                       + "Please change your password after first sign-in.")
                            .formatted(affiliate.getDisplayName(), affiliate.getCode(),
                                    siteUrl, affiliate.getCode(), siteUrl, recipient, event.rawPassword());
        } else {
            subject = vi ? "Hồ sơ đối tác chưa được duyệt — MoovPark Affiliate"
                         : "Your affiliate application was not approved — MoovPark";
            String reason = affiliate.getRejectReason() != null ? affiliate.getRejectReason() : "—";
            body = vi
                    ? "Xin chào %s,<br><br>Rất tiếc, hồ sơ đối tác giới thiệu của bạn chưa được duyệt.<br><br>Lý do: %s"
                            .formatted(affiliate.getDisplayName(), reason)
                    : "Hi %s,<br><br>Unfortunately your affiliate application was not approved.<br><br>Reason: %s"
                            .formatted(affiliate.getDisplayName(), reason);
        }

        emailService.sendEmail(recipient, subject, wrapHtml(body));
        log.info("Affiliate account-decided email queued: accountId={}, approved={}, to={}",
                event.accountId(), event.approved(), recipient);
    }

    // ===================================================
    // HELPERS
    // ===================================================

    /** Tên hiển thị của người vừa được gắn referral — Partner.name hoặc Investment.fullName. */
    private String resolveReferredName(AffiliateReferral referral) {
        if (referral.getReferredType() == AffiliateReferredType.PARTNER) {
            return partnerRepository.findById(referral.getReferredRefId())
                    .map(Partner::getName).orElse("1 khách hàng mới");
        }
        return investmentRepository.findById(referral.getReferredRefId())
                .map(Investment::getFullName).orElse("1 khách hàng mới");
    }

    /** Ưu tiên email lưu thẳng trên AffiliateAccount, fallback Partner.email nếu referrer là Partner. */
    private String resolveEmail(AffiliateAccount affiliate) {
        if (affiliate == null) return null;
        if (affiliate.getEmail() != null && !affiliate.getEmail().isBlank()) return affiliate.getEmail();
        if (affiliate.getReferrerType() == AffiliateReferrerType.PARTNER && affiliate.getReferrerRefId() != null) {
            return partnerRepository.findById(affiliate.getReferrerRefId()).map(Partner::getEmail).orElse(null);
        }
        return null;
    }

    /** true = gửi bản tiếng Việt. Partner có sourceLang/country "vi"/"VN" → vi; còn lại → en. */
    private boolean resolveVietnamese(AffiliateAccount affiliate) {
        if (affiliate == null) return true;
        if (affiliate.getReferrerType() != AffiliateReferrerType.PARTNER || affiliate.getReferrerRefId() == null) return true;
        Partner partner = partnerRepository.findById(affiliate.getReferrerRefId()).orElse(null);
        if (partner == null) return true;
        if (partner.getSourceLang() != null) return "vi".equalsIgnoreCase(partner.getSourceLang());
        return partner.getCountry() == null || "VN".equalsIgnoreCase(partner.getCountry());
    }

    private String formatAmount(Long amount, String currency) {
        long v = amount != null ? amount : 0L;
        String code = (currency == null ? "VND" : currency).toUpperCase();
        if ("SGD".equals(code)) {
            return "S$" + NumberFormat.getNumberInstance(Locale.US).format(BigDecimal.valueOf(v, 2));
        }
        return NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(v) + " ₫";
    }

    /** Wrapper HTML tối giản — mirror phong cách card trắng bo góc của EmailServiceImpl, không cần i18n key catalog. */
    private String wrapHtml(String bodyHtml) {
        return """
                <div style="background-color:#f8fafc;padding:40px 16px;font-family:'Inter',system-ui,-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif">
                  <div style="max-width:560px;margin:0 auto;background-color:#ffffff;border-radius:16px;overflow:hidden;box-shadow:0 10px 15px -3px rgba(0,0,0,0.05);border:1px solid #e2e8f0">
                    <div style="padding:28px 32px;text-align:center;border-bottom:1px solid #f1f5f9">
                      <div style="font-size:12px;font-weight:700;letter-spacing:1.5px;text-transform:uppercase;color:#127BF9">MoovPark Affiliate</div>
                    </div>
                    <div style="padding:32px;font-size:14px;line-height:1.7;color:#1e293b">
                      %s
                    </div>
                  </div>
                </div>
                """.formatted(bodyHtml);
    }
}
