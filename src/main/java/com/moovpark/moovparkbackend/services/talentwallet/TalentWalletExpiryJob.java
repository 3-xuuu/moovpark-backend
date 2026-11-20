package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.repositories.TalentWalletLotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Hằng ngày hết hạn các lô Moov Credits quá 12 tháng: mỗi lô còn dư một dòng {@code EXPIRY} và số dư ví giảm tương ứng.
 *
 * <p>An toàn khi chạy chồng hay chạy lại (hệ thống chưa có ShedLock, cùng cách {@link TalentFeeSweepJob}): mỗi ví một transaction
 * riêng, khoá dòng ví; lô đã về 0 không còn được chọn và khoá {@code expiry-lot-<id>} là UNIQUE trên sổ. Cờ pháp lý tắt thì không
 * chạy (như các job ví khác); lô quá hạn vẫn bị quét lười ngay trước mỗi khoản trừ ({@code TalentWalletService}).</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentWalletExpiryJob {

    private final TalentWalletLotRepository lotRepository;
    private final TalentWalletService walletService;
    private final TalentWalletPolicy policy;

    @Scheduled(cron = "${app.talent-wallet.expiry-cron:0 15 0 * * *}")
    public void run() {
        if (!policy.isEnabled()) return;
        int expired = expire(LocalDateTime.now());
        if (expired > 0) log.info("Talent wallet expiry: {} lot(s) expired", expired);
    }

    /** @return số lô vừa hết hạn trong lần chạy này */
    public int expire(LocalDateTime now) {
        int expired = 0;
        for (Integer walletId : lotRepository.findWalletIdsWithDueLots(now)) {
            try {
                expired += walletService.expireDueLots(walletId, now);
            } catch (Exception ex) {
                log.warn("Talent wallet expiry failed for wallet {}: {}", walletId, ex.getMessage(), ex);
            }
        }
        return expired;
    }
}
