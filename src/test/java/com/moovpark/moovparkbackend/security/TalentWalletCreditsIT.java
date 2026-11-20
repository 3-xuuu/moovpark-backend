package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentPlacement;
import com.moovpark.moovparkbackend.models.TalentWalletLot;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLedgerRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLotRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletExpiryJob;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletReconcileJob;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Moov Credits trên ví Talent (V176): lô theo lần nạp, trừ FIFO theo hạn, job hết hạn idempotent, hoàn tiền về đúng lô, nợ,
 * và cầu chì pháp lý cho khoản trừ theo hành động. Chạy trực tiếp trên service + DB thật (embedded Postgres).
 */
class TalentWalletCreditsIT extends RoleAuditTestSupport {

    @Autowired TalentWalletService wallets;
    @Autowired TalentWalletPolicy policy;
    @Autowired TalentWalletExpiryJob expiryJob;
    @Autowired TalentWalletReconcileJob reconcileJob;
    @Autowired TalentWalletRepository walletRepository;
    @Autowired TalentWalletLedgerRepository ledgerRepository;
    @Autowired TalentWalletLotRepository lotRepository;
    @Autowired InvoiceSubscriptionRepository invoiceRepository;
    @Autowired com.moovpark.moovparkbackend.repositories.TalentPlacementRepository placementRepository;

    @BeforeEach
    void enable() {
        ReflectionTestUtils.setField(policy, "enabled", true);
    }

    @AfterEach
    void disable() {
        ReflectionTestUtils.setField(policy, "enabled", false);
    }

    private Partner vnRoot() {
        Partner root = rootCenter("TC" + uid());
        root.setCountry("VN");
        return partnerRepository.save(root);
    }

    private InvoiceSubscription topUpInvoice(Partner root, long vnd) {
        return invoiceRepository.save(InvoiceSubscription.builder()
                .partnerId(root.getId()).orderId("TWL-" + uid()).email("o@test.local").fullName("Owner")
                .totalAmount(BigDecimal.valueOf(vnd)).currency("VND").planName("TALENT_WALLET_" + vnd)
                .billingPeriod(BillingPeriod.MONTHLY).purchaseType("TALENT_WALLET").paymentStatus("PENDING")
                .createdAt(LocalDateTime.now()).talentRenewalTermsAccepted(true).talentTermsVersion("2026-10-22").build());
    }

    private void topUp(Partner root, long vnd) {
        wallets.creditTopUp(topUpInvoice(root, vnd));
    }

    private Integer walletId(Partner root) {
        return walletRepository.findByRootPartnerId(root.getId()).orElseThrow().getId();
    }

    private long balance(Partner root) {
        return walletRepository.findByRootPartnerId(root.getId()).orElseThrow().getBalance();
    }

    /** Lô còn dư hoặc đã hết, theo thứ tự tạo. */
    private List<TalentWalletLot> lots(Partner root) {
        return lotRepository.findAll().stream().filter(l -> l.getWalletId().equals(walletId(root)))
                .sorted(java.util.Comparator.comparing(TalentWalletLot::getId)).toList();
    }

    private void setExpiry(TalentWalletLot lot, LocalDateTime expiresAt) {
        lot.setExpiresAt(expiresAt);
        lotRepository.save(lot);
    }

    private long entries(Partner root, TalentWalletEntryType type) {
        return ledgerRepository.firstPage(walletId(root), PageRequest.of(0, 500)).stream()
                .filter(e -> e.getEntryType() == type).count();
    }

    private TalentPlacement savedPlacement(Partner root) {
        return placementRepository.save(TalentPlacement.builder()
                .rootPartnerId(root.getId()).teacherId(ThreadLocalRandom.current().nextInt(1_000_000, 2_000_000)).classId(
                        ThreadLocalRandom.current().nextInt(1_000_000, 2_000_000))
                .sessionFee(200_000).currencyCode("VND").feeRateBps(500).validFrom(LocalDate.now().minusDays(30)).build());
    }

    private int scheduleSeq() {
        return ThreadLocalRandom.current().nextInt(1_000_000, 2_000_000);
    }

    @Test
    @DisplayName("Mỗi lần nạp tạo một lô hạn 12 tháng, số dư bằng tổng các lô")
    void topUpCreatesALotExpiringInTwelveMonths() {
        Partner root = vnRoot();
        topUp(root, 200_000);
        topUp(root, 300_000);

        var lots = lots(root);
        assertThat(lots).hasSize(2);
        assertThat(lots).extracting(TalentWalletLot::getRemainingMinor).containsExactly(200_000L, 300_000L);
        assertThat(lots.get(0).getInitialMinor()).isEqualTo(200_000L);
        assertThat(lots.get(0).getSourceLedgerId()).isNotNull();
        LocalDateTime now = LocalDateTime.now();
        assertThat(lots.get(0).getExpiresAt()).isBetween(now.plusMonths(12).minusMinutes(1), now.plusMonths(12).plusMinutes(1));
        assertThat(balance(root)).isEqualTo(500_000);
    }

    @Test
    @DisplayName("Trừ FIFO: lô sắp hết hạn trước dù tạo sau, một khoản trừ có thể rải qua nhiều lô")
    void chargeConsumesOldestExpiryFirstAcrossLots() {
        Partner root = vnRoot();
        topUp(root, 100_000);
        topUp(root, 100_000);
        var lots = lots(root);
        // Lô tạo trước hết hạn MUỘN hơn: FIFO theo hạn phải lấy lô tạo sau trước.
        setExpiry(lots.get(0), LocalDateTime.now().plusDays(300));
        setExpiry(lots.get(1), LocalDateTime.now().plusDays(30));

        wallets.charge(root.getId(), TalentWalletEntryType.BOOST, 150, "boost:test:" + uid());

        var after = lots(root);
        assertThat(after.get(1).getRemainingMinor()).isZero();          // lô hết hạn sớm hết sạch
        assertThat(after.get(0).getRemainingMinor()).isEqualTo(50_000); // phần còn lại lấy từ lô kia
        assertThat(balance(root)).isEqualTo(50_000);
        assertThat(after.stream().mapToLong(TalentWalletLot::getRemainingMinor).sum()).isEqualTo(balance(root));
    }

    @Test
    @DisplayName("Trừ Credits idempotent theo khoá: gọi lại không trừ lần hai và không kiểm lại số dư")
    void chargeIsIdempotentPerKey() {
        Partner root = vnRoot();
        topUp(root, 100_000);
        String key = "extra-post:" + uid();
        var first = wallets.charge(root.getId(), TalentWalletEntryType.EXTRA_POST, 50, key);
        var again = wallets.charge(root.getId(), TalentWalletEntryType.EXTRA_POST, 50, key);

        assertThat(again.getId()).isEqualTo(first.getId());
        assertThat(balance(root)).isEqualTo(50_000);
        assertThat(entries(root, TalentWalletEntryType.EXTRA_POST)).isEqualTo(1);
        assertThat(wallets.isCharged(key)).isTrue();
    }

    @Test
    @DisplayName("Không đủ Credits: TALENT_WALLET_INSUFFICIENT kèm giá và số dư theo Credits, ví không đổi")
    void insufficientBalanceIsRefusedWithDetails() {
        Partner root = vnRoot();
        topUp(root, 30_000);

        var error = org.assertj.core.api.Assertions.catchThrowableOfType(
                () -> wallets.charge(root.getId(), TalentWalletEntryType.BOOST, 100, "boost:x:" + uid()), BusinessException.class);

        assertThat(error.getErrorCode()).isEqualTo("TALENT_WALLET_INSUFFICIENT");
        assertThat(error.getProperties()).containsEntry("credits", 100L);
        assertThat(error.getProperties().get("balanceCredits")).isEqualTo(new BigDecimal("30"));
        assertThat(balance(root)).isEqualTo(30_000);
    }

    @Test
    @DisplayName("Cờ pháp lý tắt: mọi khoản trừ Lite trả lỗi ví tạm dừng, không chạm sổ")
    void chargeIsRefusedWhenWalletFlagIsOff() {
        Partner root = vnRoot();
        topUp(root, 100_000);
        ReflectionTestUtils.setField(policy, "enabled", false);

        var error = org.assertj.core.api.Assertions.catchThrowableOfType(
                () -> wallets.charge(root.getId(), TalentWalletEntryType.UNLOCK_CONTACT, 20, "unlock:x:" + uid()), BusinessException.class);

        assertThat(error.getErrorCode()).isEqualTo("TALENT_WALLET_LEGAL_HOLD");
        assertThat(balance(root)).isEqualTo(100_000);
    }

    @Test
    @DisplayName("charge chỉ nhận loại Lite, không nhận TOPUP / FEE / EXPIRY")
    void chargeRejectsNonLiteReasons() {
        Partner root = vnRoot();
        assertThatThrownBy(() -> wallets.charge(root.getId(), TalentWalletEntryType.TOPUP, 10, "k" + uid()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> wallets.charge(root.getId(), TalentWalletEntryType.EXPIRY, 10, "k" + uid()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Job hết hạn: một dòng EXPIRY cho mỗi lô quá hạn, hạ số dư, chạy lại không làm gì (idempotent)")
    void expiryJobWritesOneEntryPerLotAndIsIdempotent() {
        Partner root = vnRoot();
        topUp(root, 100_000);
        topUp(root, 200_000);
        var lots = lots(root);
        setExpiry(lots.get(0), LocalDateTime.now().minusDays(1));

        int first = expiryJob.expire(LocalDateTime.now());
        int second = expiryJob.expire(LocalDateTime.now());

        assertThat(first).isGreaterThanOrEqualTo(1);
        assertThat(second).isZero();
        assertThat(entries(root, TalentWalletEntryType.EXPIRY)).isEqualTo(1);
        assertThat(balance(root)).isEqualTo(200_000);
        var after = lots(root);
        assertThat(after.get(0).getRemainingMinor()).isZero();
        assertThat(after.get(1).getRemainingMinor()).isEqualTo(200_000);
        var expiry = ledgerRepository.findByIdempotencyKey("expiry-lot-" + lots.get(0).getId()).orElseThrow();
        assertThat(expiry.getAmount()).isEqualTo(-100_000);
        assertThat(reconcileJob.reconcile()).doesNotContain(walletId(root));
    }

    @Test
    @DisplayName("Credits đã hết hạn không dùng được dù job chưa chạy: trừ tiền quét lô quá hạn trước")
    void expiredCreditsCannotBeSpentBeforeTheJobRuns() {
        Partner root = vnRoot();
        topUp(root, 100_000);
        setExpiry(lots(root).get(0), LocalDateTime.now().minusMinutes(5));

        assertThatThrownBy(() -> wallets.charge(root.getId(), TalentWalletEntryType.BOOST, 10, "boost:y:" + uid()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Not enough");
        // Lần trừ bị từ chối rollback cả bước quét lười; job hằng ngày sẽ hết hạn lô này sau.
        expiryJob.expire(LocalDateTime.now());
        assertThat(entries(root, TalentWalletEntryType.EXPIRY)).isEqualTo(1);
        assertThat(balance(root)).isZero();
    }

    @Test
    @DisplayName("Hoàn phí buổi về đúng lô gốc khi lô còn hạn: số dư và lô cùng về như cũ, không sinh lô mới")
    void feeReversalGoesBackToTheOriginalLot() {
        Partner root = vnRoot();
        topUp(root, 100_000);
        TalentPlacement placement = savedPlacement(root);
        int schedule = scheduleSeq();

        wallets.chargeFee(placement, schedule);
        assertThat(balance(root)).isEqualTo(90_000);
        assertThat(lots(root).get(0).getRemainingMinor()).isEqualTo(90_000);

        wallets.reverseFee(schedule);

        assertThat(balance(root)).isEqualTo(100_000);
        assertThat(lots(root)).hasSize(1);
        assertThat(lots(root).get(0).getRemainingMinor()).isEqualTo(100_000);
        assertThat(reconcileJob.reconcile()).doesNotContain(walletId(root));
    }

    @Test
    @DisplayName("Hoàn phí khi lô gốc đã hết hạn: lô mới sống 30 ngày, lô cũ không hồi sinh")
    void feeReversalAfterTheOriginalLotExpiredCreatesAGraceLot() {
        Partner root = vnRoot();
        topUp(root, 100_000);
        TalentPlacement placement = savedPlacement(root);
        int schedule = scheduleSeq();
        wallets.chargeFee(placement, schedule);
        var original = lots(root).get(0);
        setExpiry(original, LocalDateTime.now().minusDays(1));
        expiryJob.expire(LocalDateTime.now());
        assertThat(balance(root)).isZero();

        wallets.reverseFee(schedule);

        assertThat(balance(root)).isEqualTo(10_000);
        var after = lots(root);
        assertThat(after).hasSize(2);
        assertThat(after.get(0).getRemainingMinor()).isZero();
        assertThat(after.get(1).getRemainingMinor()).isEqualTo(10_000);
        assertThat(after.get(1).getSourceLedgerId()).isNull();
        LocalDateTime now = LocalDateTime.now();
        assertThat(after.get(1).getExpiresAt()).isBetween(now.plusDays(30).minusMinutes(1), now.plusDays(30).plusMinutes(1));
        assertThat(reconcileJob.reconcile()).doesNotContain(walletId(root));
    }

    @Test
    @DisplayName("Phí buổi vượt các lô thành nợ (số dư âm); lần nạp sau trả nợ trước, số dư vẫn bằng tổng các lô")
    void feeBeyondLotsBecomesDebtAndTheNextTopUpPaysItFirst() {
        Partner root = vnRoot();
        topUp(root, 5_000);
        wallets.chargeFee(savedPlacement(root), scheduleSeq()); // 10.000đ > 5.000đ

        assertThat(balance(root)).isEqualTo(-5_000);
        assertThat(lots(root).get(0).getRemainingMinor()).isZero();

        topUp(root, 20_000);

        assertThat(balance(root)).isEqualTo(15_000);
        var lots = lots(root);
        assertThat(lots.get(1).getRemainingMinor()).isEqualTo(15_000);
        assertThat(lots.stream().mapToLong(TalentWalletLot::getRemainingMinor).sum()).isEqualTo(balance(root));
        assertThat(reconcileJob.reconcile()).doesNotContain(walletId(root));
    }

    @Test
    @DisplayName("Hoàn phí của buổi từng thành nợ: trả nợ trước, số dư vẫn bằng tổng các lô")
    void reversingAFeeThatBecameDebtKeepsLotsAndBalanceAligned() {
        Partner root = vnRoot();
        topUp(root, 5_000);
        TalentPlacement placement = savedPlacement(root);
        int schedule = scheduleSeq();
        wallets.chargeFee(placement, schedule);

        wallets.reverseFee(schedule);

        assertThat(balance(root)).isEqualTo(5_000);
        assertThat(lots(root).stream().mapToLong(TalentWalletLot::getRemainingMinor).sum()).isEqualTo(5_000);
        assertThat(reconcileJob.reconcile()).doesNotContain(walletId(root));
    }

    @Test
    @DisplayName("Snapshot của ví hiện thêm Credits và số đơn vị nhỏ nhất cho 1 Credit, giữ nguyên các trường tiền")
    void snapshotCarriesCreditsAndKeepsMoneyFields() {
        Partner root = vnRoot();
        topUp(root, 200_000);

        var snapshot = wallets.snapshot(root.getId());

        assertThat(snapshot.balance()).isEqualTo(200_000);
        assertThat(snapshot.currency()).isEqualTo("VND");
        assertThat(snapshot.creditsBalance()).isEqualTo(new BigDecimal("200"));
        assertThat(snapshot.creditsPerUnit()).isEqualTo(1_000);
        assertThat(snapshot.minTopUp()).isEqualTo(200_000);
        assertThat(snapshot.maxTopUp()).isEqualTo(10_000_000);
    }
}
