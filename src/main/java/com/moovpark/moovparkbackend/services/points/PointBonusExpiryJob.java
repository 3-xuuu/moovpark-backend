package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.repositories.PointBonusLotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Hết hạn điểm thưởng hằng đêm (docs/WALLET_POINTS_PLAN.md §4.3). Lõi ví đã tự trừ lô quá hạn ở lần chạm
 * ví kế tiếp; job này dọn cả ví không ai chạm, để số dư và báo cáo "điểm thưởng còn hiệu lực" đúng.
 *
 * <p>WHY mỗi ví một transaction ({@link PointWalletService#expireNow}): khoá từng dòng ví trong thời gian
 * ngắn, không giữ khoá cả nghìn ví một lúc khi quầy vẫn đang trừ điểm; một ví lỗi không chặn các ví khác.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PointBonusExpiryJob {

    private final PointBonusLotRepository lotRepository;
    private final PointWalletService walletService;

    @Scheduled(cron = "${app.points.bonus-expiry-cron:0 15 0 * * *}", zone = "${app.points.zone:Asia/Ho_Chi_Minh}")
    public void run() {
        int wallets = 0;
        int points = 0;
        for (Integer walletId : lotRepository.findWalletIdsWithExpiredLots(LocalDateTime.now())) {
            try {
                points += walletService.expireNow(walletId);
                wallets++;
            } catch (Exception ex) {
                log.error("Bonus expiry failed for wallet {}: {}", walletId, ex.getMessage());
            }
        }
        if (wallets > 0) log.info("Bonus expiry job: {} wallet(s), {} point(s) expired", wallets, points);
    }
}
