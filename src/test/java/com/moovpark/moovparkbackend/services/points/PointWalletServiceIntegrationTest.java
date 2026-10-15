package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointBonusLot;
import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointType;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PointBonusLotRepository;
import com.moovpark.moovparkbackend.repositories.PointLedgerEntryRepository;
import com.moovpark.moovparkbackend.repositories.PointProgramRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Credit;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Debit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Lõi ví điểm trên Postgres thật (docs/WALLET_POINTS_PLAN.md W1): thứ tự trừ điểm thưởng, lô hết
 * hạn, idempotency, các điều kiện chặn, và hai quầy trừ cùng một ví.
 *
 * <p>Không {@code @Transactional} ở class: ca đồng thời cần mỗi luồng commit thật. Mỗi ca tự dựng
 * tổ hợp riêng nên không đụng dữ liệu của nhau.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
class PointWalletServiceIntegrationTest {

    @Autowired PointWalletService walletService;
    @Autowired PointsAccessGuard accessGuard;
    @Autowired PointWalletRepository walletRepository;
    @Autowired PointLedgerEntryRepository ledgerRepository;
    @Autowired PointBonusLotRepository lotRepository;
    @Autowired PointProgramRepository programRepository;
    @Autowired PartnerRepository partnerRepository;
    @Autowired ParentRepository parentRepository;
    @Autowired TeacherRepository teacherRepository;
    @Autowired UserRepository userRepository;

    @Test
    @DisplayName("Nạp gói 500 + 50 thưởng rồi tiêu: thưởng trước, món không nhận thưởng chỉ trừ điểm nạp; mệnh giá khoá")
    void topUpThenSpendBonusFirst() {
        Fixture f = fixture(true, 5_000);

        PointLedgerEntry topUp = walletService.credit(topUp(f, 500, 50, null));
        assertThat(topUp.getPaidAfter()).isEqualTo(500);
        assertThat(topUp.getBonusAfter()).isEqualTo(50);
        assertThat(programRepository.findById(f.program().getId()).orElseThrow().isFaceValueLocked()).isTrue();

        walletService.debit(redeem(f, 30, true, null));    // nước ở quầy tổ hợp — trừ toàn thưởng
        walletService.debit(redeem(f, 100, false, null));  // lượt ở khu cho thuê — chỉ điểm nạp
        PointLedgerEntry last = walletService.debit(redeem(f, 40, true, null)); // 20 thưởng + 20 nạp

        assertThat(last.getBonusDelta()).isEqualTo(-20);
        assertThat(last.getPaidDelta()).isEqualTo(-20);
        PointWallet wallet = walletRepository.findById(f.wallet().getId()).orElseThrow();
        assertThat(wallet.getPaidBalance()).isEqualTo(380);
        assertThat(wallet.getBonusBalance()).isZero();
        assertThat(ledgerRepository.findByWalletIdOrderByIdAsc(wallet.getId()))
                .extracting(PointLedgerEntry::getEntryType, PointLedgerEntry::getPaidAfter, PointLedgerEntry::getBonusAfter)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(PointLedgerEntryType.TOPUP, 500, 50),
                        org.assertj.core.groups.Tuple.tuple(PointLedgerEntryType.REDEEM, 500, 20),
                        org.assertj.core.groups.Tuple.tuple(PointLedgerEntryType.REDEEM, 400, 20),
                        org.assertj.core.groups.Tuple.tuple(PointLedgerEntryType.REDEEM, 380, 0));
        assertThat(openLots(wallet)).isEmpty();
    }

    @Test
    @DisplayName("Điểm thưởng trừ lô hết hạn sớm nhất trước, dù lô đó cộng sau")
    void bonusLotsSpendEarliestExpiryFirst() {
        Fixture f = fixture(true, null);
        LocalDateTime now = LocalDateTime.now();
        walletService.credit(bonus(f, 10, now.plusDays(10)));
        walletService.credit(bonus(f, 10, now.plusDays(5)));

        walletService.debit(redeem(f, 15, true, null));

        List<PointBonusLot> lots = lotRepository.findAll().stream()
                .filter(lot -> lot.getWalletId().equals(f.wallet().getId()))
                .sorted(java.util.Comparator.comparing(PointBonusLot::getExpiresAt))
                .toList();
        assertThat(lots).extracting(PointBonusLot::getRemainingPoints).containsExactly(0, 5);
    }

    @Test
    @DisplayName("Lô thưởng quá hạn bị trừ khỏi ví ở lần chạm kế tiếp và không tiêu được")
    void expiredBonusIsRemovedBeforeAnyOperation() {
        Fixture f = fixture(true, null);
        walletService.credit(topUp(f, 100, 20, null));
        PointBonusLot lot = openLots(walletRepository.findById(f.wallet().getId()).orElseThrow()).get(0);
        lot.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        lotRepository.save(lot);

        PointLedgerEntry spend = walletService.debit(redeem(f, 10, true, null));

        assertThat(spend.getBonusDelta()).isZero();
        assertThat(spend.getPaidDelta()).isEqualTo(-10);
        assertThat(ledgerRepository.findByWalletIdOrderByIdAsc(f.wallet().getId()))
                .extracting(PointLedgerEntry::getEntryType, PointLedgerEntry::getBonusDelta)
                .contains(org.assertj.core.groups.Tuple.tuple(PointLedgerEntryType.BONUS_EXPIRE, -20));
        PointWallet wallet = walletRepository.findById(f.wallet().getId()).orElseThrow();
        assertThat(wallet.getBonusBalance()).isZero();
        assertThat(wallet.getPaidBalance()).isEqualTo(90);
    }

    @Test
    @DisplayName("Gọi lại cùng idempotencyKey: trả dòng cũ, không cộng / trừ lần hai")
    void replayWithSameKeyAppliesOnce() {
        Fixture f = fixture(true, null);
        String topUpKey = "topup-" + uid();
        PointLedgerEntry first = walletService.credit(topUp(f, 100, 0, topUpKey));
        PointLedgerEntry again = walletService.credit(topUp(f, 100, 0, topUpKey));
        assertThat(again.getId()).isEqualTo(first.getId());

        String redeemKey = "redeem-" + uid();
        walletService.debit(redeem(f, 30, true, redeemKey));
        walletService.debit(redeem(f, 30, true, redeemKey));

        assertThat(walletRepository.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(70);
        assertThat(ledgerRepository.findByWalletIdOrderByIdAsc(f.wallet().getId())).hasSize(2);
    }

    @Test
    @DisplayName("Cùng khoá ở hai ví (hai tổ hợp): hai thao tác độc lập, khoá lưu kèm ví")
    void sameKeyOnTwoWalletsIsIndependent() {
        Fixture a = fixture(true, null);
        Fixture b = fixture(true, null);
        String key = "pos-" + uid();

        PointLedgerEntry first = walletService.credit(topUp(a, 100, 0, key));
        PointLedgerEntry second = walletService.credit(topUp(b, 100, 0, key));

        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(first.getIdempotencyKey()).isEqualTo("w" + a.wallet().getId() + ":" + key);
        assertThat(walletRepository.findById(b.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(100);
        assertThatThrownBy(() -> walletService.credit(topUp(a, 1, 0, "k".repeat(65))))
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode())
                        .isEqualTo("POINT_IDEMPOTENCY_KEY_TOO_LONG"));
    }

    @Test
    @DisplayName("Ví đã chạm trần điểm nạp: nạp thêm bị chặn, nhưng huỷ đơn / sửa sai vẫn trả điểm được")
    void balanceCapOnlyBlocksTopUps() {
        Fixture f = fixture(true, 100);
        walletService.credit(topUp(f, 100, 0, null));
        walletService.debit(redeem(f, 30, false, null));
        walletService.credit(topUp(f, 30, 0, null)); // lại chạm trần 100

        PointLedgerEntry voided = walletService.credit(new Credit(f.wallet().getId(), PointLedgerEntryType.REDEEM_VOID,
                30, 0, null, null, null, null, "Huỷ đơn"));
        assertThat(voided.getPaidAfter()).isEqualTo(130);
        walletService.credit(new Credit(f.wallet().getId(), PointLedgerEntryType.ADJUST, 5, 0, null,
                null, null, null, "Sửa sai"));
        assertThatThrownBy(() -> walletService.credit(topUp(f, 1, 0, null)))
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo("POINT_BALANCE_LIMIT"));
    }

    @Test
    @DisplayName("Huỷ đơn: thưởng về đúng lô cũ giữ hạn cũ; lô đã hết hạn thì chỉ trả điểm nạp")
    void voidReturnsBonusToTheOriginalLotOnlyWhileItIsValid() {
        Fixture f = fixture(true, null);
        walletService.credit(topUp(f, 100, 20, null));
        PointBonusLot lot = openLots(walletRepository.findById(f.wallet().getId()).orElseThrow()).get(0);

        PointLedgerEntry first = walletService.redeem(new PointWalletService.Redeem(f.wallet().getId(), 20, PointType.REWARD,
                null, null, null, null));
        assertThat(first.getBonusDelta()).isEqualTo(-20);
        walletService.voidRedeem(first.getId(), null, "void-a-" + uid(), "Huỷ");
        PointBonusLot back = lotRepository.findById(lot.getId()).orElseThrow();
        assertThat(back.getRemainingPoints()).isEqualTo(20);
        assertThat(back.getExpiresAt()).isEqualTo(lot.getExpiresAt());

        PointLedgerEntry second = walletService.redeem(new PointWalletService.Redeem(f.wallet().getId(), 10, PointType.REWARD,
                null, null, null, null));
        assertThat(second.getBonusDelta()).as("trần thưởng của đơn").isEqualTo(-10);
        PointBonusLot expiring = lotRepository.findById(lot.getId()).orElseThrow(); // còn 10 sau lần trừ thứ hai
        expiring.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        lotRepository.save(expiring);
        PointLedgerEntry voided = walletService.voidRedeem(second.getId(), null, "void-b-" + uid(), "Huỷ");
        assertThat(voided).as("lô đã hết hạn: không có điểm để hoàn").isNull();
        PointWallet wallet = walletRepository.findById(f.wallet().getId()).orElseThrow();
        assertThat(wallet.getPaidBalance()).isEqualTo(100);
        assertThat(wallet.getBonusBalance()).isZero();
    }

    @Test
    @DisplayName("Không đủ điểm: từ chối, ví và sổ giữ nguyên")
    void insufficientPointsChangeNothing() {
        Fixture f = fixture(true, null);
        walletService.credit(topUp(f, 50, 0, null));

        assertThatThrownBy(() -> walletService.debit(redeem(f, 60, true, null)))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo("POINT_INSUFFICIENT_BALANCE"));

        assertThat(walletRepository.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(50);
        assertThat(ledgerRepository.findByWalletIdOrderByIdAsc(f.wallet().getId())).hasSize(1);
    }

    @Test
    @DisplayName("Trần điểm nạp, chương trình tắt, ví khoá: chặn luồng của khách, vẫn cho sửa sai / hoàn tiền")
    void guardsBlockCustomerFlowsOnly() {
        Fixture capped = fixture(true, 5_000);
        assertThatThrownBy(() -> walletService.credit(topUp(capped, 5_001, 0, null)))
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo("POINT_BALANCE_LIMIT"));

        Fixture off = fixture(false, null);
        assertThatThrownBy(() -> walletService.credit(topUp(off, 10, 0, null)))
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo("POINT_PROGRAM_DISABLED"));
        walletService.credit(new Credit(off.wallet().getId(), PointLedgerEntryType.ADJUST, 10, 0, null,
                null, null, null, "Sửa sai"));

        Fixture locked = fixture(true, null);
        walletService.credit(topUp(locked, 100, 0, null));
        PointWallet w = walletRepository.findById(locked.wallet().getId()).orElseThrow();
        w.setStatus(PointWalletStatus.LOCKED);
        walletRepository.save(w);
        assertThatThrownBy(() -> walletService.debit(redeem(locked, 10, true, null)))
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo("POINT_WALLET_LOCKED"));
        PointLedgerEntry refund = walletService.debit(new Debit(w.getId(), PointLedgerEntryType.REFUND, 100, false,
                null, null, null, "Hoàn tiền"));
        assertThat(refund.getPaidAfter()).isZero();
    }

    @Test
    @DisplayName("Ví: tạo một lần cho mỗi người ở mỗi tổ hợp, người ngoài tổ hợp bị chặn")
    void walletIsUniquePerOwnerAndScopedToTheComplex() {
        Fixture f = fixture(true, null);
        PointWallet again = walletService.getOrCreate(f.root().getId(), PointWalletOwnerType.PARENT, f.wallet().getOwnerId());
        assertThat(again.getId()).isEqualTo(f.wallet().getId());

        Integer teacherId = teacherOf(f.root());
        PointWallet teacherWallet = walletService.getOrCreate(f.root().getId(), PointWalletOwnerType.TEACHER, teacherId);
        assertThat(teacherWallet.getId()).isNotEqualTo(f.wallet().getId());
        assertThat(teacherWallet.getStatus()).isEqualTo(PointWalletStatus.ACTIVE);

        Partner otherComplex = complex();
        assertThatThrownBy(() -> walletService.getOrCreate(otherComplex.getId(), PointWalletOwnerType.PARENT,
                f.wallet().getOwnerId()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("Hai quầy cùng trừ một ví: không bao giờ âm, đúng số lần thành công")
    void concurrentDebitsNeverOverspend() throws Exception {
        Fixture f = fixture(true, null);
        walletService.credit(topUp(f, 100, 0, null));

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                try {
                    walletService.debit(redeem(f, 30, true, null));
                    return true;
                } catch (BusinessException e) {
                    assertThat(e.getErrorCode()).isEqualTo("POINT_INSUFFICIENT_BALANCE");
                    return false;
                }
            }));
        }
        start.countDown();
        int succeeded = 0;
        for (Future<Boolean> r : results) {
            if (r.get(60, TimeUnit.SECONDS)) succeeded++;
        }
        pool.shutdown();

        assertThat(succeeded).isEqualTo(3);
        assertThat(walletRepository.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(10);
        assertThat(ledgerRepository.findByWalletIdOrderByIdAsc(f.wallet().getId()))
                .filteredOn(e -> e.getEntryType() == PointLedgerEntryType.REDEEM)
                .hasSize(3);
    }

    @Test
    @DisplayName("Ví điểm có ở cây COMPLEX và CENTER Hyper License; CENTER gói khác thì không")
    void availabilityNeedsAComplexOrHyperCenterRoot() {
        Partner complex = complex();
        Partner hyper = partnerRepository.save(Partner.builder()
                .name("Center " + uid()).type(PartnerType.CENTER).userId(owner(UserRole.CENTER).getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").build());
        Partner pro = partnerRepository.save(Partner.builder()
                .name("Center " + uid()).type(PartnerType.CENTER).userId(owner(UserRole.CENTER).getId())
                .status(PartnerStatus.ACTIVATE).planName("PRO").build());

        assertThat(accessGuard.isAvailable(complex.getId())).isTrue();
        assertThat(accessGuard.isAvailable(hyper.getId())).isTrue();
        assertThat(accessGuard.isAvailable(pro.getId())).isFalse();
    }

    // ─────────────────────────── fixtures ───────────────────────────

    private record Fixture(Partner root, PointProgram program, PointWallet wallet) {}

    private Fixture fixture(boolean enabled, Integer maxBalancePoints) {
        Partner root = complex();
        PointProgram program = programRepository.save(PointProgram.builder()
                .rootPartnerId(root.getId())
                .enabled(enabled)
                .unitName("điểm")
                .faceValue(new BigDecimal("1000.00"))
                .currencyCode("VND")
                .bonusExpiryDays(90)
                .maxBalancePoints(maxBalancePoints)
                .build());
        PointWallet wallet = walletService.getOrCreate(root.getId(), PointWalletOwnerType.PARENT, parentOf(root));
        return new Fixture(root, program, wallet);
    }

    private Credit topUp(Fixture f, int paid, int bonus, String key) {
        return new Credit(f.wallet().getId(), PointLedgerEntryType.TOPUP, paid, bonus, null, null, null, key, null);
    }

    private Credit bonus(Fixture f, int bonus, LocalDateTime expiresAt) {
        return new Credit(f.wallet().getId(), PointLedgerEntryType.BONUS_GRANT, 0, bonus, expiresAt, null, null, null,
                "Khuyến mãi");
    }

    private Debit redeem(Fixture f, int points, boolean allowBonus, String key) {
        return new Debit(f.wallet().getId(), PointLedgerEntryType.REDEEM, points, allowBonus, null, null, key, null);
    }

    private List<PointBonusLot> openLots(PointWallet wallet) {
        return lotRepository.findByWalletIdAndRemainingPointsGreaterThanOrderByExpiresAtAscIdAsc(wallet.getId(), 0);
    }

    private Partner complex() {
        return partnerRepository.save(Partner.builder()
                .name("Complex " + uid()).type(PartnerType.COMPLEX).userId(owner(UserRole.COMPLEX).getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").country("VN").build());
    }

    private Integer parentOf(Partner root) {
        Parent p = new Parent();
        p.setUserId(owner(UserRole.PARENT).getId());
        p.setPartnerId(root.getId());
        p.setFullName("Parent " + uid());
        return parentRepository.save(p).getId();
    }

    private Integer teacherOf(Partner root) {
        return teacherRepository.save(Teacher.builder()
                .userId(owner(UserRole.TEACHER).getId())
                .rootTenantId(root.getId())
                .fullName("Teacher " + uid())
                .build()).getId();
    }

    private User owner(UserRole role) {
        String name = role.name().toLowerCase() + "-" + uid();
        return userRepository.save(User.builder()
                .username(name + "@test.local").email(name + "@test.local").password("{noop}x")
                .fullName(name).isActive(true).roles(Set.of(role)).build());
    }

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
