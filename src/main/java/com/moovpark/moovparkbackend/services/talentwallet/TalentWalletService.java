package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentPlacement;
import com.moovpark.moovparkbackend.models.TalentWallet;
import com.moovpark.moovparkbackend.models.TalentWalletLedgerEntry;
import com.moovpark.moovparkbackend.models.TalentWalletLot;
import com.moovpark.moovparkbackend.models.TalentWalletLotUse;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentPlacementRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLedgerRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLotRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLotUseRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Ví phí Talent: nạp trước, trừ theo buổi, KHÔNG hoàn / rút tiền. Nơi DUY NHẤT đổi {@code talent_wallets.balance}.
 *
 * <p>Thứ tự mọi lần ghi: khoá dòng ví → tra lại theo {@code idempotency_key} → đổi số dư → ghi đúng một dòng sổ.
 * Khoá dòng bằng {@code refresh(PESSIMISTIC_WRITE)} (như {@code PointWalletService}) để không dùng nhầm bản cũ còn trong
 * persistence context; idempotency tra SAU khoá để hai luồng cùng khoá không cùng thấy "chưa có".</p>
 *
 * <p><b>Moov Credits (V176):</b> số dư vẫn là tiền thật (đơn vị nhỏ nhất); Credits chỉ là cách hiện và định giá
 * ({@link CreditConversion}). Mỗi lần nạp tạo một lô hạn 12 tháng ({@code talent_wallet_lots}); mọi khoản trừ (phí 5% mỗi buổi
 * và phí theo hành động của Lite) lấy lô sắp hết hạn trước. Hằng số bất biến: {@code số dư = tổng remaining các lô − nợ}, nợ ≥ 0
 * (nợ chỉ sinh ra khi phí buổi đã dạy vượt các lô, và lần nạp / hoàn sau trả nợ trước).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentWalletService {

    private final TalentWalletRepository walletRepository;
    private final TalentWalletLedgerRepository ledgerRepository;
    private final TalentWalletLotRepository lotRepository;
    private final TalentWalletLotUseRepository lotUseRepository;
    private final TalentPlacementRepository placementRepository;
    private final PartnerRepository partnerRepository;
    private final TalentWalletPolicy policy;
    private final TalentFeeRateService feeRates;
    private final EntityManager entityManager;

    /** Ảnh chụp để hiện cho trung tâm. */
    public record Snapshot(String currency, long balance, boolean locked, boolean enabled, long minTopUp, long maxTopUp,
                           long lowBalanceThreshold, String termsVersion, int feeRateBps,
                           /** Số dư quy ra Moov Credits: số nguyên khi chia hết, có phần lẻ chỉ khi không chia hết. */
                           BigDecimal creditsBalance,
                           /**
                            * Số đơn vị NHỎ NHẤT của loại tiền ví cho 1 Credit (VND đồng: 1000, USD cent: 5), KHÔNG phải
                            * số Credits trên một đơn vị tiền. Web dùng để đổi số tiền ví ⇄ Credits.
                            */
                           long creditsPerUnit) {}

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
                policy.currentTermsVersion(), feeRates.rateFor(rootId),
                CreditConversion.toCredits(currency, balance), CreditConversion.minorPerCredit(currency));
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

    /** Credits sắp hết hạn: tổng các lô hết hạn trong {@code expiring-soon-days} ngày tới và hạn gần nhất. */
    public record ExpiringSoon(BigDecimal credits, LocalDateTime expiresAt) {}

    /** Một dòng sổ cho nhà tuyển dụng: số tiền đã quy ra Credits (có dấu), hạn của lô nếu là dòng nạp. */
    public record CreditLedgerRow(Integer id, TalentWalletEntryType entryType, BigDecimal credits, LocalDateTime createdAt,
                                  LocalDateTime expiresAt) {}

    /** @return null nếu không có lô nào sắp hết hạn */
    @Transactional(readOnly = true)
    public ExpiringSoon expiringSoon(Integer rootId) {
        TalentWallet wallet = walletRepository.findByRootPartnerId(rootId).orElse(null);
        if (wallet == null) return null;
        LocalDateTime now = LocalDateTime.now();
        List<TalentWalletLot> lots = lotRepository.findExpiringBetween(wallet.getId(), now,
                now.plusDays(policy.expiringSoonDays()));
        if (lots.isEmpty()) return null;
        long minor = lots.stream().mapToLong(TalentWalletLot::getRemainingMinor).sum();
        return new ExpiringSoon(CreditConversion.toCredits(wallet.getCurrencyCode(), minor), lots.get(0).getExpiresAt());
    }

    /** Sổ phân trang quy ra Credits, mới nhất trước. */
    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<CreditLedgerRow> creditLedger(Integer rootId, org.springframework.data.domain.Pageable page) {
        TalentWallet wallet = walletRepository.findByRootPartnerId(rootId).orElse(null);
        if (wallet == null) return org.springframework.data.domain.Page.empty(page);
        org.springframework.data.domain.Page<TalentWalletLedgerEntry> rows = ledgerRepository.findByWalletIdOrderByIdDesc(wallet.getId(), page);
        Map<Integer, LocalDateTime> expiryByTopUp = lotRepository.findBySourceLedgerIdIn(rows.stream()
                        .filter(e -> e.getEntryType() == TalentWalletEntryType.TOPUP).map(TalentWalletLedgerEntry::getId).toList())
                .stream().collect(java.util.stream.Collectors.toMap(TalentWalletLot::getSourceLedgerId, TalentWalletLot::getExpiresAt));
        return rows.map(e -> new CreditLedgerRow(e.getId(), e.getEntryType(),
                CreditConversion.toCredits(wallet.getCurrencyCode(), e.getAmount()), e.getCreatedAt(), expiryByTopUp.get(e.getId())));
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
        // Nợ (nếu có) trả trước: lô mới chỉ nhận phần còn lại, nên số dư = tổng các lô vẫn đúng.
        long lotAmount = amount - Math.min(amount, debtOf(wallet));
        TalentWalletLedgerEntry entry = apply(wallet, TalentWalletEntryType.TOPUP, amount, key,
                invoice.getId(), null, null, invoice.getTalentTermsVersion());
        LocalDateTime now = LocalDateTime.now();
        if (lotAmount > 0) {
            newLot(wallet, entry.getId(), lotAmount, now, now.plusMonths(policy.creditExpiryMonths()));
        }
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
        // Lô quá hạn bị quét trước khi trừ: Credits hết hạn không được dùng để trả phí.
        expireDue(wallet, LocalDateTime.now());
        TalentWalletLedgerEntry entry = apply(wallet, TalentWalletEntryType.FEE, -fee, key, null, scheduleId, placement.getId(), null);
        consumeLots(wallet, entry, fee);
        return entry;
    }

    /**
     * Trừ Credits cho một hành động trả phí của Talent Lite (tin thứ 4, đẩy tin, mở liên hệ gia sư chủ động tìm). Idempotent theo
     * {@code idempotencyKey} (vd {@code extra-post:<jobPostId>}): gọi lại cùng khoá trả dòng cũ, KHÔNG trừ lần hai và KHÔNG kiểm lại số
     * dư. Ví không hoàn tiền nên không có chiều ngược lại ở đây.
     *
     * <p>Khác {@link #chargeFee}: đây là khoản khách chủ động mua nên bị TỪ CHỐI khi hết tiền
     * ({@code TALENT_WALLET_INSUFFICIENT}) chứ không cho ví âm; cờ pháp lý tắt thì từ chối với {@code TALENT_WALLET_LEGAL_HOLD}.</p>
     *
     * @param reason một trong {@link TalentWalletEntryType#isLiteCharge()}
     * @param credits giá tính bằng Credits, dương
     */
    @Transactional
    public TalentWalletLedgerEntry charge(Integer rootId, TalentWalletEntryType reason, long credits, String idempotencyKey) {
        if (reason == null || !reason.isLiteCharge()) {
            throw new IllegalArgumentException("Not a Lite charge reason: " + reason);
        }
        if (credits <= 0) throw new IllegalArgumentException("Charge needs positive credits: " + idempotencyKey);
        policy.assertSpendAllowed();
        TalentWallet wallet = lock(getOrCreate(rootId).getId());
        TalentWalletLedgerEntry replay = ledgerRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
        if (replay != null) return replay;
        expireDue(wallet, LocalDateTime.now());
        long price = CreditConversion.toMinor(wallet.getCurrencyCode(), credits);
        if (wallet.getBalance() < price) {
            throw insufficient(wallet, credits);
        }
        TalentWalletLedgerEntry entry = apply(wallet, reason, -price, idempotencyKey, null, null, null, null);
        consumeLots(wallet, entry, price);
        log.info("Talent wallet charged: root={}, reason={}, credits={}, balance={}, key={}",
                rootId, reason, credits, wallet.getBalance(), idempotencyKey);
        return entry;
    }

    /** Khoản trừ này đã được ghi chưa (vd tin đã trả phí tin thêm) — để không đòi xác nhận / kiểm số dư lần hai. */
    @Transactional(readOnly = true)
    public boolean isCharged(String idempotencyKey) {
        return ledgerRepository.existsByIdempotencyKey(idempotencyKey);
    }

    private BusinessException insufficient(TalentWallet wallet, long credits) {
        return new BusinessException("TALENT_WALLET_INSUFFICIENT", "Not enough Moov Credits: need " + credits + ".",
                Map.of("credits", credits,
                        "balanceCredits", CreditConversion.toCredits(wallet.getCurrencyCode(), wallet.getBalance())));
    }

    /**
     * Quét các lô đã hết hạn của một ví: mỗi lô còn dư ghi đúng một dòng {@code EXPIRY} (khoá {@code expiry-lot-<id>}) và hạ số dư.
     * Idempotent: lô đã về 0 không còn được chọn, và khoá chặn dòng thứ hai nếu lô nào đó bị chọn lại.
     *
     * @return số lô vừa hết hạn
     */
    @Transactional
    public int expireDueLots(Integer walletId, LocalDateTime now) {
        return expireDue(lock(walletId), now);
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
        long refund = -fee.getAmount();
        LocalDateTime now = LocalDateTime.now();
        long balanceBefore = wallet.getBalance();
        long restoredToLots = restoreToLots(wallet, fee, refund, now);
        // Phần phí từng thành nợ (không lấy từ lô nào) chỉ trả nợ còn lại; dư ra thì thành lô mới để số dư vẫn bằng tổng các lô.
        long debtNow = Math.max(0, lotRepository.sumRemaining(wallet.getId()) - (balanceBefore + restoredToLots));
        long uncovered = refund - restoredToLots;
        long extra = uncovered - Math.min(uncovered, debtNow);
        if (extra > 0) newLot(wallet, null, extra, now, now.plusDays(policy.refundGraceDays()));
        TalentWalletLedgerEntry entry = apply(wallet, TalentWalletEntryType.FEE_REVERSAL, refund, key,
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

    /** Nợ của ví: phần tổng các lô lớn hơn số dư, tức số phí buổi đã dạy mà các lô không đủ trả. Luôn ≥ 0. */
    private long debtOf(TalentWallet wallet) {
        return Math.max(0, lotRepository.sumRemaining(wallet.getId()) - wallet.getBalance());
    }

    private TalentWalletLot newLot(TalentWallet wallet, Integer sourceLedgerId, long amount, LocalDateTime purchasedAt,
                                   LocalDateTime expiresAt) {
        return lotRepository.save(TalentWalletLot.builder().walletId(wallet.getId()).sourceLedgerId(sourceLedgerId)
                .initialMinor(amount).remainingMinor(amount).purchasedAt(purchasedAt).expiresAt(expiresAt).build());
    }

    /** Hết hạn mọi lô quá hạn của ví đã khoá. */
    private int expireDue(TalentWallet wallet, LocalDateTime now) {
        int expired = 0;
        for (TalentWalletLot lot : lotRepository.findDue(wallet.getId(), now)) {
            long remaining = lot.getRemainingMinor();
            lot.setRemainingMinor(0);
            lotRepository.save(lot);
            String key = "expiry-lot-" + lot.getId();
            if (ledgerRepository.existsByIdempotencyKey(key)) continue;
            apply(wallet, TalentWalletEntryType.EXPIRY, -remaining, key, null, null, null, null);
            log.info("Talent wallet credits expired: wallet={}, lot={}, amount={} {}",
                    wallet.getId(), lot.getId(), remaining, wallet.getCurrencyCode());
            expired++;
        }
        return expired;
    }

    /**
     * Trừ {@code amount} khỏi các lô FIFO (sắp hết hạn trước) và ghi từng phần lấy từ lô nào để hoàn tiền sau này. Phần vượt các lô
     * (phí buổi đã dạy khi ví hết) không ghi gì: nó là nợ, xem {@link #debtOf}.
     */
    private void consumeLots(TalentWallet wallet, TalentWalletLedgerEntry entry, long amount) {
        long left = amount;
        for (TalentWalletLot lot : lotRepository.findOpenFifo(wallet.getId())) {
            if (left <= 0) break;
            long take = Math.min(left, lot.getRemainingMinor());
            lot.setRemainingMinor(lot.getRemainingMinor() - take);
            lotRepository.save(lot);
            lotUseRepository.save(TalentWalletLotUse.builder().ledgerId(entry.getId()).lotId(lot.getId()).amountMinor(take).build());
            left -= take;
        }
    }

    /**
     * Hoàn một khoản trừ về lô nó đã lấy: lô còn hạn thì cộng lại đúng lô đó (giữ nguyên hạn gốc); lô đã hết hạn thì tạo lô mới
     * sống {@code refund-grace-days} ngày (nếu cộng vào lô cũ thì job hết hạn sẽ nuốt khoản hoàn ngay, nếu lấy hạn cũ thì cũng
     * vậy). Khoản trừ cũ không có dòng lô (trừ trước V176) cũng không còn lô gốc để cộng, nên coi như phần "không lấy từ lô nào".
     *
     * @return tổng đã trả về các lô (≤ {@code refund})
     */
    private long restoreToLots(TalentWallet wallet, TalentWalletLedgerEntry fee, long refund, LocalDateTime now) {
        long left = refund;
        for (TalentWalletLotUse use : lotUseRepository.findByLedgerIdOrderByIdAsc(fee.getId())) {
            long back = Math.min(use.getAmountMinor(), left);
            if (back <= 0) break;
            TalentWalletLot lot = lotRepository.findById(use.getLotId()).orElse(null);
            if (lot != null && lot.getExpiresAt().isAfter(now)) {
                lot.setRemainingMinor(lot.getRemainingMinor() + back);
                lotRepository.save(lot);
            } else {
                newLot(wallet, null, back, now, now.plusDays(policy.refundGraceDays()));
            }
            left -= back;
        }
        return refund - left;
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
