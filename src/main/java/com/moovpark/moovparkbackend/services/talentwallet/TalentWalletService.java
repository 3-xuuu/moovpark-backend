package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentPlacement;
import com.moovpark.moovparkbackend.models.TalentWallet;
import com.moovpark.moovparkbackend.models.TalentWalletLedgerEntry;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentPlacementRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLedgerRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Ví phí Talent: nạp trước, trừ theo buổi, KHÔNG hoàn / rút tiền. Nơi DUY NHẤT đổi {@code talent_wallets.balance}.
 *
 * <p>Thứ tự mọi lần ghi: khoá dòng ví → tra lại theo {@code idempotency_key} → đổi số dư → ghi đúng một dòng sổ.
 * Khoá dòng bằng {@code refresh(PESSIMISTIC_WRITE)} (như {@code PointWalletService}) để không dùng nhầm bản cũ còn trong
 * persistence context; idempotency tra SAU khoá để hai luồng cùng khoá không cùng thấy "chưa có".</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentWalletService {

    private final TalentWalletRepository walletRepository;
    private final TalentWalletLedgerRepository ledgerRepository;
    private final TalentPlacementRepository placementRepository;
    private final PartnerRepository partnerRepository;
    private final TalentWalletPolicy policy;
    private final TalentFeeRateService feeRates;
    private final EntityManager entityManager;

    /** Ảnh chụp để hiện cho trung tâm. */
    public record Snapshot(String currency, long balance, boolean locked, boolean enabled, long minTopUp, long maxTopUp,
                           long lowBalanceThreshold, String termsVersion, int feeRateBps) {}

    /** Một dòng sổ để hiện. */
    public record LedgerRow(Integer id, TalentWalletEntryType type, long amount, long balanceAfter, Integer scheduleId,
                            Integer placementId, LocalDateTime createdAt) {}

    /** Ví của trung tâm gốc, tạo nếu chưa có. Loại tiền chốt lúc tạo theo nước của trung tâm. */
    @Transactional
    public TalentWallet getOrCreate(Integer rootId) {
        return walletRepository.findByRootPartnerId(rootId).orElseGet(() -> {
            walletRepository.insertIfAbsent(rootId, currencyOf(rootId));
            return walletRepository.findByRootPartnerId(rootId)
                    .orElseThrow(() -> new IllegalStateException("Talent wallet missing after insert: root=" + rootId));
        });
    }

    /** Loại tiền của trung tâm: ví đã có thì theo ví, chưa có thì theo nước. */
    @Transactional(readOnly = true)
    public String currencyOf(Integer rootId) {
        return walletRepository.findByRootPartnerId(rootId).map(TalentWallet::getCurrencyCode)
                .orElseGet(() -> CurrencyResolver.resolveSubscriptionCurrency(partnerRepository.findById(rootId)
                        .orElseThrow(() -> new ResourceNotFoundException("Partner not found: #" + rootId)).getCountry()));
    }

    @Transactional(readOnly = true)
    public Snapshot snapshot(Integer rootId) {
        TalentWallet wallet = walletRepository.findByRootPartnerId(rootId).orElse(null);
        String currency = wallet != null ? wallet.getCurrencyCode() : currencyOf(rootId);
        long balance = wallet != null ? wallet.getBalance() : 0L;
        return new Snapshot(currency, balance, policy.isEnabled() && balance <= 0, policy.isEnabled(),
                policy.minTopUp(currency), policy.maxTopUp(currency), policy.lowBalanceThreshold(currency),
                policy.currentTermsVersion(), feeRates.rateFor(rootId));
    }

    @Transactional(readOnly = true)
    public List<LedgerRow> ledger(Integer rootId, Integer beforeId, int limit) {
        TalentWallet wallet = walletRepository.findByRootPartnerId(rootId).orElse(null);
        if (wallet == null) return List.of();
        PageRequest page = PageRequest.of(0, Math.max(1, Math.min(limit, 100)));
        List<TalentWalletLedgerEntry> rows = beforeId == null
                ? ledgerRepository.firstPage(wallet.getId(), page)
                : ledgerRepository.pageBefore(wallet.getId(), beforeId, page);
        return rows.stream().map(e -> new LedgerRow(e.getId(), e.getEntryType(), e.getAmount(), e.getBalanceAfter(),
                e.getScheduleId(), e.getPlacementId(), e.getCreatedAt())).toList();
    }

    /**
     * Cộng tiền một đơn nạp đã thanh toán. Gọi từ {@code SubscriptionServiceImpl.upgradePartnerPlan} khi đơn chuyển PAID —
     * "tiền đã về thì phải ghi": không từ chối ở đây, chỉ idempotent (webhook về hai lần không cộng hai lần).
     */
    @Transactional
    public TalentWalletLedgerEntry creditTopUp(InvoiceSubscription invoice) {
        if (invoice.getTotalAmount() == null || invoice.getTotalAmount().signum() <= 0) {
            throw new IllegalArgumentException("Talent wallet top-up needs a positive amount: " + invoice.getOrderId());
        }
        long amount = invoice.getTotalAmount().longValueExact();
        TalentWallet wallet = lock(getOrCreate(invoice.getPartnerId()).getId());
        String key = "topup-" + invoice.getId();
        TalentWalletLedgerEntry replay = ledgerRepository.findByIdempotencyKey(key).orElse(null);
        if (replay != null) return replay;
        if (!wallet.getCurrencyCode().equalsIgnoreCase(invoice.getCurrency())) {
            // Ví chốt loại tiền lúc tạo; đơn nạp khác loại tiền là bug ở checkout, không âm thầm quy đổi.
            throw new BusinessException("TALENT_WALLET_CURRENCY_MISMATCH",
                    "Top-up currency " + invoice.getCurrency() + " differs from wallet currency " + wallet.getCurrencyCode());
        }
        TalentWalletLedgerEntry entry = apply(wallet, TalentWalletEntryType.TOPUP, amount, key,
                invoice.getId(), null, null, invoice.getTalentTermsVersion());
        log.info("Talent wallet topped up: root={}, amount={} {}, balance={}, order={}",
                wallet.getRootPartnerId(), amount, wallet.getCurrencyCode(), wallet.getBalance(), invoice.getOrderId());
        return entry;
    }

    /**
     * Trừ phí một buổi đã dạy. Idempotent theo buổi: job chạy chồng hay chạy lại không trừ hai lần.
     *
     * @return dòng sổ mới, hoặc dòng cũ nếu buổi đã được tính phí
     */
    @Transactional
    public TalentWalletLedgerEntry chargeFee(TalentPlacement placement, Integer scheduleId) {
        long fee = placement.feePerSession();
        if (fee <= 0) return null;
        TalentWallet wallet = lock(getOrCreate(placement.getRootPartnerId()).getId());
        String key = "fee-" + scheduleId;
        TalentWalletLedgerEntry replay = ledgerRepository.findByIdempotencyKey(key).orElse(null);
        if (replay != null) return replay;
        if (!wallet.getCurrencyCode().equalsIgnoreCase(placement.getCurrencyCode())) {
            log.error("Talent fee skipped, currency mismatch: placement={}, wallet={}", placement.getId(), wallet.getId());
            return null;
        }
        return apply(wallet, TalentWalletEntryType.FEE, -fee, key, null, scheduleId, placement.getId(), null);
    }

    /**
     * Buổi đã tính phí rồi bị huỷ: trả đúng phí đó vào ví. Không có phí để đảo (buổi chưa từng tính) thì không làm gì.
     * Tiền chỉ quay lại ví, không ra khỏi ví.
     */
    @Transactional
    public TalentWalletLedgerEntry reverseFee(Integer scheduleId) {
        TalentWalletLedgerEntry fee = ledgerRepository.findByIdempotencyKey("fee-" + scheduleId).orElse(null);
        if (fee == null) return null;
        TalentWallet wallet = lock(fee.getWalletId());
        String key = "rev-" + scheduleId;
        TalentWalletLedgerEntry replay = ledgerRepository.findByIdempotencyKey(key).orElse(null);
        if (replay != null) return replay;
        TalentWalletLedgerEntry entry = apply(wallet, TalentWalletEntryType.FEE_REVERSAL, -fee.getAmount(), key,
                null, scheduleId, fee.getPlacementId(), null);
        log.info("Talent fee reversed: schedule={}, amount={}, wallet={}", scheduleId, entry.getAmount(), wallet.getId());
        return entry;
    }

    /**
     * Buổi đã tính phí cho gia sư Talent nhưng sau đó đổi sang giáo viên khác dạy: gia sư Talent không còn dạy buổi này nên trả
     * phí về ví. Giáo viên mới có placement riêng cũng không bị tính lại cho buổi này (mỗi buổi chỉ một dòng phí, xem
     * {@code ux_talent_ledger_fee_schedule}). Đổi sang chính gia sư đó, hoặc buổi chưa từng tính phí, thì không làm gì.
     */
    @Transactional
    public TalentWalletLedgerEntry reverseFeeIfTeacherChanged(Integer scheduleId, Integer newTeacherId) {
        TalentWalletLedgerEntry fee = ledgerRepository.findByIdempotencyKey("fee-" + scheduleId).orElse(null);
        if (fee == null || fee.getPlacementId() == null) return null;
        Integer chargedTeacher = placementRepository.findById(fee.getPlacementId()).map(TalentPlacement::getTeacherId).orElse(null);
        if (chargedTeacher == null || chargedTeacher.equals(newTeacherId)) return null;
        return reverseFee(scheduleId);
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private TalentWallet lock(Integer walletId) {
        TalentWallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Talent wallet not found: #" + walletId));
        entityManager.refresh(wallet, LockModeType.PESSIMISTIC_WRITE);
        return wallet;
    }

    private TalentWalletLedgerEntry apply(TalentWallet wallet, TalentWalletEntryType type, long delta, String key,
                                          Integer invoiceId, Integer scheduleId, Integer placementId, String termsVersion) {
        wallet.setBalance(wallet.getBalance() + delta);
        // Số dư lên lại trên ngưỡng thì gỡ cờ "đã nhắc" để lần thấp sau được nhắc lại.
        if (wallet.getLowBalanceNotifiedAt() != null
                && wallet.getBalance() > policy.lowBalanceThreshold(wallet.getCurrencyCode())) {
            wallet.setLowBalanceNotifiedAt(null);
        }
        walletRepository.save(wallet);
        return ledgerRepository.save(TalentWalletLedgerEntry.builder()
                .walletId(wallet.getId()).entryType(type).amount(delta).balanceAfter(wallet.getBalance())
                .invoiceId(invoiceId).scheduleId(scheduleId).placementId(placementId).termsVersion(termsVersion)
                .idempotencyKey(key).build());
    }
}
