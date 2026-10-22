package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Đối soát hằng đêm: số dư ví phải bằng tổng {@code amount} của sổ. Lệch nghĩa là có đường nào đó ghi số dư mà không qua
 * {@code TalentWalletService}; job chỉ báo (log ERROR) chứ không tự sửa, vì sửa tiền cần người xem (mẫu:
 * {@code PointBalanceReconciliationJob}).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentWalletReconcileJob {

    private final TalentWalletRepository walletRepository;
    private final TalentWalletPolicy policy;

    @Scheduled(cron = "${app.talent-wallet.reconcile-cron:0 30 3 * * *}")
    public void run() {
        if (!policy.isEnabled()) return;
        List<Integer> bad = reconcile();
        if (!bad.isEmpty()) log.error("Talent wallet out of balance with its ledger: wallets={}", bad);
    }

    /** @return id các ví lệch sổ; rỗng nếu khớp hết */
    public List<Integer> reconcile() {
        return walletRepository.findWalletIdsOutOfBalance();
    }
}
