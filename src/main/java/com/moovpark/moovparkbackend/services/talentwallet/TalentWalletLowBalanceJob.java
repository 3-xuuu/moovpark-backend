package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.models.TalentWallet;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Nhắc chủ trung tâm nạp thêm khi số dư ví phí Talent xuống tới ngưỡng. Mỗi đợt thấp chỉ nhắc một lần: gửi xong đánh dấu
 * {@code low_balance_notified_at}, {@code TalentWalletService} gỡ dấu khi số dư lên lại trên ngưỡng (mẫu:
 * {@code LowBalanceReminderJob}).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentWalletLowBalanceJob {

    private final TalentWalletRepository walletRepository;
    private final PartnerRepository partnerRepository;
    private final EmailService emailService;
    private final TalentWalletPolicy policy;
    private final TransactionTemplate transactions;

    @Scheduled(cron = "${app.talent-wallet.low-balance-cron:0 0 9 * * *}")
    public void run() {
        if (!policy.isEnabled()) return;
        int sent = remind();
        if (sent > 0) log.info("Talent wallet low balance: {} center(s) notified", sent);
    }

    /** @return số trung tâm vừa nhắc */
    public int remind() {
        int sent = 0;
        for (String currency : List.of("VND", "USD")) {
            for (TalentWallet wallet : walletRepository.findLowUnnotified(currency, policy.lowBalanceThreshold(currency))) {
                try {
                    if (notifyOwner(wallet)) sent++;
                } catch (Exception ex) {
                    log.warn("Talent wallet low-balance notice failed for wallet {}: {}", wallet.getId(), ex.getMessage(), ex);
                }
            }
        }
        return sent;
    }

    private record Owner(String email, String name, boolean vietnamese, boolean lite) {}

    private boolean notifyOwner(TalentWallet wallet) {
        // Partner.user là quan hệ lazy: đọc trong transaction, không để job (không có transaction) chạm vào.
        Owner owner = transactions.execute(s -> partnerRepository.findById(wallet.getRootPartnerId())
                // Lite đăng nhập bằng OTP email, không có dòng users: lấy email của chính tổ chức.
                .filter(p -> p.isTalentLite() || p.getUser() != null)
                .map(p -> new Owner(p.isTalentLite() ? p.getEmail() : p.getUser().getEmail(), p.getName(),
                        CurrencyResolver.isVietnam(p.getCountry()), p.isTalentLite() || p.isTalentLiteRules()))
                .orElse(null));
        if (owner == null || owner.email() == null || owner.email().isBlank()) return false;
        String balance = wallet.getBalance() + ("USD".equals(wallet.getCurrencyCode()) ? " cents USD" : " VND");
        String subject;
        String body;
        if (owner.lite()) {
            // Talent Lite không có tuyển gia sư Hired / lớp đang chạy: chỉ nói số Credits còn lại và việc gì sẽ dừng.
            String credits = CreditConversion.toCredits(wallet.getCurrencyCode(), wallet.getBalance()).toPlainString();
            subject = owner.vietnamese() ? "Moov Credits sắp hết" : "Your Moov Credits are running low";
            body = owner.vietnamese()
                    ? "<p>Tài khoản <b>" + owner.name() + "</b> còn " + credits + " Moov Credits. "
                      + "Khi hết Credits, bạn không đăng thêm tin quá 3 tin miễn phí hoặc đẩy tin được. "
                      + "Nạp thêm tại mục Ví Credits trên talent.moovpark.com.</p>"
                    : "<p><b>" + owner.name() + "</b> has " + credits + " Moov Credits left. "
                      + "At zero you cannot post beyond the 3 free listings or boost a listing. "
                      + "Top up under Wallet on talent.moovpark.com.</p>";
        } else {
            subject = owner.vietnamese() ? "Center Credit Wallet sắp hết số dư" : "Your Center Credit Wallet is running low";
            body = owner.vietnamese()
                    ? "<p>Số dư Center Credit Wallet của <b>" + owner.name() + "</b> còn " + balance
                      + ". Khi số dư về 0, trung tâm sẽ không giao (Hired) gia sư mới được. "
                      + "Đăng tin tuyển và lớp đang chạy vẫn bình thường. Vui lòng nạp thêm trong MoovOS, mục Center Credit Wallet.</p>"
                    : "<p>The Center Credit Wallet balance of <b>" + owner.name() + "</b> is " + balance
                      + ". At zero you cannot hire new tutors; posting jobs and running classes are unaffected. "
                      + "Top up under Center Credit Wallet in MoovOS.</p>";
        }
        emailService.sendEmail(owner.email(), subject, body);
        transactions.executeWithoutResult(s -> walletRepository.findById(wallet.getId()).ifPresent(w -> {
            w.setLowBalanceNotifiedAt(LocalDateTime.now());
            walletRepository.save(w);
        }));
        return true;
    }
}
