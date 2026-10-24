package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Khoá dịch vụ khi ví phí Talent hết số dư: chỉ chặn GIAO GIA SƯ MỚI (hire). Cố ý không chặn đăng tin — đăng tin miễn phí, phí chỉ phát sinh khi
 * buổi dạy của gia sư đã tuyển diễn ra — và không chặn gì khác: lớp đang chạy vẫn dạy, Kanban vẫn xem và chuyển giai đoạn được (xem docs/TALENT_CREDITS_TRD_REVIEW.md mục 4). Cờ tắt thì không chặn.
 */
@Component
@RequiredArgsConstructor
public class TalentWalletGuard {

    public static final String ERROR_EMPTY = "TALENT_WALLET_EMPTY";

    private final TalentWalletRepository walletRepository;
    private final TalentWalletPolicy policy;

    /** @param rootId trung tâm gốc (luôn qua {@code Partner.resolveTenantRootId()}) */
    @Transactional(readOnly = true)
    public void assertCanSpend(Integer rootId) {
        if (!policy.isEnabled() || rootId == null) return;
        long balance = walletRepository.findByRootPartnerId(rootId).map(w -> w.getBalance()).orElse(0L);
        if (balance <= 0) {
            throw new BusinessException(ERROR_EMPTY,
                    "Your Center Credit Wallet is empty. Top up the Center Credit Wallet to hire tutors.");
        }
    }
}
