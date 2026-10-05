package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Đối soát số dư ví điểm hằng đêm (docs/WALLET_POINTS_PLAN.md §7.11, W5b): số dư trên ví phải bằng tổng sổ điểm, và
 * số dư thưởng phải bằng tổng điểm còn lại của các lô. Lõi ví giữ bất biến này trong mỗi transaction; job chỉ để phát
 * hiện sửa tay trong DB hoặc lỗi chưa biết — lệch thì log ERROR, KHÔNG tự sửa (sửa sai số dư là việc của con người).
 *
 * <p>Chạy sau job hết hạn điểm thưởng (00:15) để lô vừa dọn đã khớp số dư.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PointBalanceReconciliationJob {

    private final PointWalletRepository walletRepository;

    @Scheduled(cron = "${app.points.reconcile-cron:0 0 1 * * *}", zone = "${app.points.zone:Asia/Ho_Chi_Minh}")
    @Transactional(readOnly = true)
    public List<Integer> run() {
        List<Integer> mismatched = walletRepository.findWalletIdsOutOfBalance();
        if (!mismatched.isEmpty()) {
            log.error("Points reconciliation: {} wallet(s) out of balance with the ledger / bonus lots: {}",
                    mismatched.size(), mismatched);
        }
        return mismatched;
    }
}
