package com.moovpark.moovparkbackend.services.affiliate.impl;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.AffiliatePayout;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.AffiliatePayoutRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateAccountDecidedEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateAccountRegisteredEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateCommissionAccruedEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateCommissionApprovedEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliatePayoutPaidEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateReferralCreatedEvent;
import com.moovpark.moovparkbackend.utils.EmailLayout;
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
import java.util.List;
import java.util.Locale;

/**
 * Email báo đối tác affiliate — hoa hồng phát sinh / được duyệt / đã chi tiền,
 * cộng thông báo nội bộ cho SYSTEM_ADMIN khi có việc cần duyệt.
 *
 * WHY @TransactionalEventListener(AFTER_COMMIT) + @Async — mirror SubscriptionPaidEmailListener?
 * -> Cùng lý do hệt: event publish TRONG transaction của caller (accrueSaas/
 *    approveCommission/markPayoutPaid). Gửi mail trước khi commit mà tx sau đó
 *    rollback → báo tin giả. @Async để không chặn response.
 *
 * WHY toàn bộ mail tiếng Anh (bỏ nhánh song ngữ vi/en cũ)?
 * -> Đối tác affiliate không còn 100% là Partner VN như giả định ban đầu: KOL tự
 *    đăng ký (referrerType=STANDALONE) không gắn với tenant nào nên không có
 *    sourceLang/country để suy ra ngôn ngữ — nhánh cũ mặc định trả tiếng Việt cho
 *    MỌI KOL, sai với chương trình hướng quốc tế. Một ngôn ngữ chung = không đoán
 *    sai. Khi cần đa ngữ thật thì thêm cột locale trên affiliate_accounts, không
 *    suy ngược từ Partner.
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
    private final UserRepository userRepository;
    private final EmailService emailService;

    /** Base URL web chính — dựng link giới thiệu + link đăng nhập trong mail. */
    @org.springframework.beans.factory.annotation.Value("${app.affiliate.site-url:https://moovpark.com}")
    private String siteUrl;

    /**
     * Hộp thư nội bộ nhận cảnh báo affiliate. Bỏ trống → gửi tới mọi user
     * SYSTEM_ADMIN (mirror {@code PortalRecipientResolver.fallbackAdminRecipients}).
     */
    @org.springframework.beans.factory.annotation.Value("${app.affiliate.admin-notification-email:}")
    private String configuredAdminEmail;

    /**
     * Hoa hồng vừa PHÁT SINH (HOLD) — khách đã trả tiền thật.
     *
     * <p>Bắn 2 mail: KOL biết khách của mình đã mua, admin biết có việc cần duyệt.
     * Trước đây cả 2 phía im lặng cho tới khi admin tình cờ mở trang commissions —
     * mà chính admin mới là người phải bấm duyệt, nên không ai được nhắc.</p>
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onCommissionAccrued(AffiliateCommissionAccruedEvent event) {
        AffiliateCommission commission = commissionRepository.findById(event.commissionId()).orElse(null);
        if (commission == null) return;
        AffiliateAccount affiliate = accountRepository.findById(commission.getAffiliateId()).orElse(null);
        if (affiliate == null) return;

        String amount = formatAmount(commission.getCommissionAmount(), commission.getCurrency());
        // switch (không ternary) để thêm nguồn mới không âm thầm rơi vào nhãn sai —
        // MANUAL_ADJUSTMENT từng bị ternary cũ gán nhầm nhãn "franchise royalty".
        String sourceLabel = switch (commission.getSourceType()) {
            case SAAS_INVOICE -> "subscription purchase";
            case FRANCHISE_ROYALTY -> "franchise royalty";
            case MANUAL_ADJUSTMENT -> "manual adjustment";
        };

        // 1. Mail cho KOL
        String recipient = resolveEmail(affiliate);
        if (recipient != null) {
            String body = EmailLayout.p("Hi " + EmailLayout.esc(affiliate.getDisplayName()) + ",")
                    + EmailLayout.p("Good news — a customer you referred has just paid, so a new commission "
                            + "has been recorded on your account.")
                    + EmailLayout.table(
                            "Commission", amount,
                            "Rate", commission.getCommissionPercent() + "%",
                            "Source", sourceLabel,
                            "Your code", EmailLayout.esc(affiliate.getCode()))
                    + EmailLayout.p("It is now pending review by our team. You will be notified again once it "
                            + "is approved and once the payout is sent.")
                    + EmailLayout.button(siteUrl + "/affiliate", "Open your dashboard")
                    + EmailLayout.signature();
            emailService.sendEmail(recipient, "New commission recorded — MoovPark Affiliate",
                    EmailLayout.wrap("New commission recorded", body));
            log.info("Affiliate commission-accrued email queued: commissionId={}, to={}",
                    event.commissionId(), recipient);
        }

        // 2. Mail nội bộ cho admin — có việc cần duyệt
        String adminBody = EmailLayout.p("A new affiliate commission is awaiting approval.")
                + EmailLayout.table(
                        "Affiliate", EmailLayout.esc(affiliate.getDisplayName()),
                        "Code", EmailLayout.esc(affiliate.getCode()),
                        "Amount", amount,
                        "Rate", commission.getCommissionPercent() + "%",
                        "Source", sourceLabel,
                        "Commission ID", String.valueOf(commission.getId()))
                + EmailLayout.button(siteUrl + "/admin/system/affiliate", "Review the commission");
        for (String admin : adminRecipients()) {
            emailService.sendEmail(admin, "Affiliate commission awaiting approval — MoovPark",
                    EmailLayout.wrap("Commission awaiting approval", adminBody));
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onCommissionApproved(AffiliateCommissionApprovedEvent event) {
        AffiliateCommission commission = commissionRepository.findById(event.commissionId()).orElse(null);
        if (commission == null) return;
        AffiliateAccount affiliate = accountRepository.findById(commission.getAffiliateId()).orElse(null);
        String recipient = resolveEmail(affiliate);
        if (recipient == null) return;

        String amount = formatAmount(commission.getCommissionAmount(), commission.getCurrency());
        String body = EmailLayout.p("Hi " + EmailLayout.esc(affiliate.getDisplayName()) + ",")
                + EmailLayout.p("Your commission has been approved and is now pending payout.")
                + EmailLayout.table(
                        "Commission", amount,
                        "Your code", EmailLayout.esc(affiliate.getCode()))
                + EmailLayout.button(siteUrl + "/affiliate", "Open your dashboard")
                + EmailLayout.signature();

        emailService.sendEmail(recipient, "Commission approved — MoovPark Affiliate",
                EmailLayout.wrap("Commission approved", body));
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
        if (affiliate == null) return;
        String referredName = resolveReferredName(referral);

        // 1. Mail cho KOL
        String recipient = resolveEmail(affiliate);
        if (recipient != null) {
            String body = EmailLayout.p("Hi " + EmailLayout.esc(affiliate.getDisplayName()) + ",")
                    + EmailLayout.p("<strong>" + EmailLayout.esc(referredName) + "</strong> just signed up through "
                            + "your referral code.")
                    + EmailLayout.table(
                            "Referred", EmailLayout.esc(referredName),
                            "Your code", EmailLayout.esc(affiliate.getCode()))
                    + EmailLayout.p("Commission will be recorded once they upgrade to a paid plan.")
                    + EmailLayout.button(siteUrl + "/affiliate", "Open your dashboard")
                    + EmailLayout.signature();

            emailService.sendEmail(recipient, "New referral signed up — MoovPark Affiliate",
                    EmailLayout.wrap("New referral signed up", body));
            log.info("Affiliate referral-created email queued: referralId={}, to={}", event.referralId(), recipient);
        }

        // 2. Mail nội bộ cho admin — biết mã đang chạy, dò gian lận sớm hơn là
        // đợi tới lúc commission phát sinh (có thể vài tháng sau).
        String adminBody = EmailLayout.p("A new referral was attributed to an affiliate.")
                + EmailLayout.table(
                        "Affiliate", EmailLayout.esc(affiliate.getDisplayName()),
                        "Code", EmailLayout.esc(affiliate.getCode()),
                        "Referred", EmailLayout.esc(referredName),
                        "Source", EmailLayout.esc(String.valueOf(referral.getSource())));
        for (String admin : adminRecipients()) {
            emailService.sendEmail(admin, "New affiliate referral recorded — MoovPark",
                    EmailLayout.wrap("New affiliate referral", adminBody));
        }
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

        String amount = formatAmount(payout.getTotalAmount(), payout.getCurrency());
        String body = EmailLayout.p("Hi " + EmailLayout.esc(affiliate.getDisplayName()) + ",")
                + EmailLayout.p("MoovPark has sent your commission payout. Thank you for partnering with us.")
                + EmailLayout.table(
                        "Payout amount", amount,
                        "Your code", EmailLayout.esc(affiliate.getCode()))
                + EmailLayout.button(siteUrl + "/affiliate", "Open your dashboard")
                + EmailLayout.signature();

        emailService.sendEmail(recipient, "Commission payout sent — MoovPark Affiliate",
                EmailLayout.wrap("Commission payout sent", body));
        log.info("Affiliate payout-paid email queued: payoutId={}, to={}", event.payoutId(), recipient);
    }

    /**
     * KOL vừa tự nộp hồ sơ đăng ký (status=PENDING) — báo SYSTEM_ADMIN có việc
     * cần duyệt. Trước đây hồ sơ nằm im tuyệt đối, không ai biết có KOL mới
     * cho tới khi admin tình cờ mở tab Accounts (cùng bệnh với commission
     * trước khi vá — xem onCommissionAccrued). Không gửi gì cho KOL ở bước
     * này vì họ vừa tự bấm submit, biết rõ hồ sơ đã nộp.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onAccountRegistered(AffiliateAccountRegisteredEvent event) {
        AffiliateAccount affiliate = accountRepository.findById(event.accountId()).orElse(null);
        if (affiliate == null) return;

        String body = EmailLayout.p("A new affiliate application is awaiting review.")
                + EmailLayout.table(
                        "Name", EmailLayout.esc(affiliate.getDisplayName()),
                        "Email", EmailLayout.esc(affiliate.getEmail()),
                        "Code", EmailLayout.esc(affiliate.getCode()) + " (inactive until approved)")
                + EmailLayout.button(siteUrl + "/admin/system/affiliate", "Review the application");
        for (String admin : adminRecipients()) {
            emailService.sendEmail(admin, "New affiliate application awaiting review — MoovPark",
                    EmailLayout.wrap("New affiliate application", body));
        }
        log.info("Affiliate account-registered email queued: accountId={}", event.accountId());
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

        String subject;
        String html;

        if (event.approved()) {
            subject = "Your affiliate application is approved — MoovPark";
            html = EmailLayout.wrap("Your affiliate application is approved",
                    EmailLayout.p("Hi " + EmailLayout.esc(affiliate.getDisplayName()) + ",")
                            + EmailLayout.p("Your affiliate application has been approved. Here is everything "
                                    + "you need to get started:")
                            + EmailLayout.table(
                                    "Your referral code", EmailLayout.esc(affiliate.getCode()),
                                    "Referral link", siteUrl + "/r/" + EmailLayout.esc(affiliate.getCode()),
                                    "Sign-in email", EmailLayout.esc(recipient),
                                    "Password", EmailLayout.esc(event.rawPassword()))
                            + EmailLayout.button(siteUrl + "/affiliate", "Sign in to your dashboard")
                            + EmailLayout.callout("For your account security, please change this password "
                                    + "after your first sign-in.")
                            + EmailLayout.signature());
        } else {
            subject = "Your affiliate application was not approved — MoovPark";
            String reason = affiliate.getRejectReason() != null ? affiliate.getRejectReason() : "—";
            html = EmailLayout.wrap("Your affiliate application was not approved",
                    EmailLayout.p("Hi " + EmailLayout.esc(affiliate.getDisplayName()) + ",")
                            + EmailLayout.p("Unfortunately your affiliate application was not approved.")
                            + EmailLayout.callout(EmailLayout.esc(reason))
                            + EmailLayout.signature());
        }

        emailService.sendEmail(recipient, subject, html);
        log.info("Affiliate account-decided email queued: accountId={}, approved={}, to={}",
                event.accountId(), event.approved(), recipient);
    }

    // ===================================================
    // HELPERS
    // ===================================================

    /**
     * Hộp thư nội bộ nhận cảnh báo affiliate — property cấu hình nếu có, fallback
     * mọi user SYSTEM_ADMIN. Mirror {@code PortalRecipientResolver}: giữ 1 seam
     * duy nhất để sau này đổi người nhận mà không đụng listener.
     */
    private List<String> adminRecipients() {
        if (configuredAdminEmail != null && !configuredAdminEmail.isBlank()) {
            return List.of(configuredAdminEmail.trim());
        }
        return userRepository.findByRole(UserRole.SYSTEM_ADMIN).stream()
                .map(User::getEmail)
                .filter(email -> email != null && !email.isBlank())
                .toList();
    }

    /** Tên hiển thị của người vừa được gắn referral — Partner.name hoặc Investment.fullName. */
    private String resolveReferredName(AffiliateReferral referral) {
        if (referral.getReferredType() == AffiliateReferredType.PARTNER) {
            return partnerRepository.findById(referral.getReferredRefId())
                    .map(Partner::getName).orElse("A new customer");
        }
        return investmentRepository.findById(referral.getReferredRefId())
                .map(Investment::getFullName).orElse("A new customer");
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

    private String formatAmount(Long amount, String currency) {
        long v = amount != null ? amount : 0L;
        String code = (currency == null ? "VND" : currency).toUpperCase();
        if ("SGD".equals(code)) {
            return "S$" + NumberFormat.getNumberInstance(Locale.US).format(BigDecimal.valueOf(v, 2));
        }
        return NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(v) + " ₫";
    }

}
