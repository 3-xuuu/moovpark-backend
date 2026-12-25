package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.CheckIn;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentPlacement;
import com.moovpark.moovparkbackend.models.TalentWallet;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.TalentPlacementRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLedgerRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import com.moovpark.moovparkbackend.services.AttendanceService;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentFeeSweepJob;
import com.moovpark.moovparkbackend.services.talentwallet.TalentPlacementService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletGuard;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Ví phí Talent (V95): nạp trước, trừ theo buổi gia sư Talent đã dạy, không hoàn tiền; khoá đăng tin / giao lớp khi hết số dư;
 * check-in chỉ của đúng giáo viên được xếp lịch.
 */
class TalentWalletIT extends RoleAuditTestSupport {

    @Autowired TalentWalletService wallets;
    @Autowired TalentWalletGuard guard;
    @Autowired TalentWalletPolicy policy;
    @Autowired TalentFeeSweepJob sweep;
    @Autowired TalentPlacementService placements;
    @Autowired TalentWalletRepository walletRepository;
    @Autowired TalentWalletLedgerRepository ledgerRepository;
    @Autowired TalentPlacementRepository placementRepository;
    @Autowired InvoiceSubscriptionRepository invoiceRepository;
    @Autowired SubscriptionService subscriptions;
    @Autowired AttendanceService attendance;
    @Autowired com.moovpark.moovparkbackend.services.AttendanceReportService reports;
    @Autowired com.moovpark.moovparkbackend.services.talentwallet.TalentWalletReconcileJob reconcileJob;
    /** Ảnh check-in / check-out đi qua GCS (@Primary): mock để test không gọi mạng. */
    @org.springframework.boot.test.mock.mockito.MockBean com.moovpark.moovparkbackend.services.FileService fileService;

    /** Buổi hôm nay (giờ trung tâm) mở check-in cả ngày, để test không phụ thuộc giờ chạy. */
    private static org.springframework.mock.web.MockMultipartFile photo() {
        return new org.springframework.mock.web.MockMultipartFile("file", "p.png", "image/png", new byte[]{1, 2, 3});
    }

    /** Buổi dài 1 giờ kết thúc sau {@code minutes} phút (giờ trung tâm); qua nửa đêm thì bắt đầu từ 00:00 của ngày kết thúc. */
    private ClassSchedule endingIn(ClassSchedule cs, Partner root, long minutes) {
        LocalDateTime end = supportClock.now(root.getId()).plusMinutes(minutes).withSecond(0).withNano(0);
        LocalDateTime start = end.minusHours(1);
        if (!start.toLocalDate().equals(end.toLocalDate())) start = end.toLocalDate().atStartOfDay();
        cs.setDate(end.toLocalDate());
        cs.setStartTime(start.toLocalTime());
        cs.setEndTime(end.toLocalTime());
        return classScheduleRepository.save(cs);
    }

    private ClassSchedule openAllDay(ClassSchedule cs, Partner root) {
        cs.setDate(supportClock.today(root.getId()));
        cs.setStartTime(LocalTime.MIN);
        cs.setEndTime(LocalTime.of(23, 59));
        return classScheduleRepository.save(cs);
    }

    @BeforeEach
    void enable() {
        ReflectionTestUtils.setField(policy, "enabled", true);
        org.mockito.Mockito.when(fileService.saveImageFile(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyLong())).thenReturn("check-ins/test.png");
    }

    @AfterEach
    void disable() {
        ReflectionTestUtils.setField(policy, "enabled", false);
        ReflectionTestUtils.setField((Object) org.springframework.test.util.AopTestUtils.getTargetObject(attendance), "checkInEarlyMinutes", 30);
    }

    /**
     * Buổi kết thúc gần nửa đêm bị dời sang 00:00 hôm sau; check-in mở 30 phút trước giờ bắt đầu thì có lúc chưa mở. Test
     * check-out không kiểm cửa sổ check-in nên mở rộng nó (khôi phục ở {@link #disable()}).
     */
    private void openCheckInAnyTime() {
        ReflectionTestUtils.setField((Object) org.springframework.test.util.AopTestUtils.getTargetObject(attendance), "checkInEarlyMinutes", 24 * 60);
    }

    private final class Setup {
        final Partner root = rootCenter("TW" + uid());
        final Integer teacher = teacherIdOf(teacherOf(root));
        final ClassEntity clazz;
        TalentPlacement placement;

        Setup() {
            // Ví chốt loại tiền theo nước của trung tâm: VN → VND (fixture mặc định không phải VN).
            root.setCountry("VN");
            partnerRepository.save(root);
            clazz = classOf(root);
            clazz.setTeacherId(teacher);
            classRepository.save(clazz);
        }

        /** Mở placement: phí 10 Point = 10.000đ/buổi. */
        Setup placed() {
            wallets.getOrCreate(root.getId());
            placement = placementRepository.save(TalentPlacement.builder()
                    .rootPartnerId(root.getId()).teacherId(teacher).classId(clazz.getId())
                    .sessionFee(200_000).currencyCode("VND").feePoints(10)
                    .validFrom(supportClock.today(root.getId()).minusDays(30)).build());
            return this;
        }

        ClassSchedule taught() {
            return taughtSession(clazz, teacher, root);
        }

        long balance() {
            return walletRepository.findByRootPartnerId(root.getId()).map(TalentWallet::getBalance).orElse(0L);
        }

        InvoiceSubscription topUpInvoice(long amount) {
            return invoiceRepository.save(InvoiceSubscription.builder()
                    .partnerId(root.getId()).orderId("TWL-" + uid()).email("o@test.local").fullName("Owner")
                    .totalAmount(BigDecimal.valueOf(amount)).currency("VND").planName("TALENT_WALLET_" + amount)
                    .billingPeriod(BillingPeriod.MONTHLY).purchaseType("TALENT_WALLET").paymentStatus("PENDING")
                    .createdAt(LocalDateTime.now()).talentRenewalTermsAccepted(true).talentTermsVersion("2026-10-22")
                    .build());
        }

        long entries(TalentWalletEntryType type) {
            Integer walletId = walletRepository.findByRootPartnerId(root.getId()).orElseThrow().getId();
            return ledgerRepository.firstPage(walletId, org.springframework.data.domain.PageRequest.of(0, 500)).stream()
                    .filter(e -> e.getEntryType() == type).count();
        }
    }

    @Test
    @DisplayName("Nạp ví: đơn PAID cộng đúng một lần dù webhook về hai lần")
    void topUpIsCreditedOnceWhenTheWebhookRepeats() {
        Setup s = new Setup();
        InvoiceSubscription invoice = s.topUpInvoice(500_000);

        subscriptions.applyPaidInvoice(invoice.getOrderId(), "TX1");
        subscriptions.applyPaidInvoice(invoice.getOrderId(), "TX1");
        wallets.creditTopUp(invoiceRepository.findById(invoice.getId()).orElseThrow());

        assertThat(s.balance()).isEqualTo(500_000);
        assertThat(s.entries(TalentWalletEntryType.TOPUP)).isEqualTo(1);
    }

    @Test
    @DisplayName("Tính phí: mỗi buổi đã dạy bị trừ đúng số Point cố định, chạy lại job không trừ trùng")
    void sweepChargesEachTaughtSessionOnce() {
        Setup s = new Setup().placed();
        wallets.creditTopUp(s.topUpInvoice(500_000));
        s.taught();
        s.taught();

        assertThat(sweep.sweep()).isEqualTo(2);
        assertThat(sweep.sweep()).isZero();

        assertThat(s.balance()).isEqualTo(500_000 - 2 * 10_000);
        assertThat(s.entries(TalentWalletEntryType.FEE)).isEqualTo(2);
    }

    @Test
    @DisplayName("Tính phí: buổi chưa diễn ra, chưa check-in hoặc đã huỷ thì không bị tính")
    void sweepSkipsSessionsThatWereNotTaught() {
        Setup s = new Setup().placed();
        LocalDate today = supportClock.today(s.root.getId());

        ClassSchedule future = scheduleOf(s.clazz, s.teacher, s.root.getId());
        future.setDate(today.plusDays(3));
        classScheduleRepository.save(future);
        checkInRepository.save(CheckIn.builder().scheduleId(future.getId()).teacherId(s.teacher).build());

        ClassSchedule noCheckIn = scheduleOf(s.clazz, s.teacher, s.root.getId());
        noCheckIn.setDate(today.minusDays(1));
        classScheduleRepository.save(noCheckIn);

        ClassSchedule cancelled = s.taught();
        cancelled.setStatus(ScheduleStatus.CANCELLED);
        classScheduleRepository.save(cancelled);

        assertThat(sweep.sweep()).isZero();
        assertThat(s.balance()).isZero();
    }

    @Test
    @DisplayName("Tính phí: lớp của giáo viên không qua Talent (không có placement) không bị tính")
    void classWithoutPlacementIsNeverCharged() {
        Setup s = new Setup();
        wallets.getOrCreate(s.root.getId());
        s.taught();

        assertThat(sweep.sweep()).isZero();
        assertThat(s.balance()).isZero();
    }

    @Test
    @DisplayName("Tính phí: hai luồng trừ cùng một buổi chỉ ghi một dòng phí")
    void concurrentChargesForOneSessionWriteOneEntry() throws Exception {
        Setup s = new Setup().placed();
        wallets.creditTopUp(s.topUpInvoice(500_000));
        ClassSchedule cs = s.taught();

        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Object>> tasks = java.util.stream.IntStream.range(0, 4)
                    .<Callable<Object>>mapToObj(i -> () -> wallets.chargeFee(s.placement, cs.getId())).toList();
            for (Future<Object> f : pool.invokeAll(tasks)) f.get();
        } finally {
            pool.shutdownNow();
        }

        assertThat(s.entries(TalentWalletEntryType.FEE)).isEqualTo(1);
        assertThat(s.balance()).isEqualTo(500_000 - 10_000);
    }

    @Test
    @DisplayName("Huỷ buổi đã tính phí: trả đúng phí đó vào ví một lần, buổi chưa tính phí thì không đảo")
    void cancellingAChargedSessionReversesTheFeeIntoTheWallet() {
        Setup s = new Setup().placed();
        wallets.creditTopUp(s.topUpInvoice(500_000));
        ClassSchedule charged = s.taught();
        ClassSchedule neverCharged = scheduleOf(s.clazz, s.teacher, s.root.getId());
        sweep.sweep();
        assertThat(s.balance()).isEqualTo(490_000);

        wallets.reverseFee(charged.getId());
        wallets.reverseFee(charged.getId());
        assertThat(wallets.reverseFee(neverCharged.getId())).isNull();

        assertThat(s.balance()).isEqualTo(500_000);
        assertThat(s.entries(TalentWalletEntryType.FEE_REVERSAL)).isEqualTo(1);
    }

    @Test
    @DisplayName("Khoá dịch vụ: số dư ≤ 0 chặn giao gia sư (Hired), nạp lại thì mở; cờ tắt thì không chặn")
    void guardBlocksWhenTheBalanceIsEmpty() {
        Setup s = new Setup().placed();

        assertThatThrownBy(() -> guard.assertCanSpend(s.root.getId()))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(TalentWalletGuard.ERROR_EMPTY));

        wallets.creditTopUp(s.topUpInvoice(100_000));
        guard.assertCanSpend(s.root.getId());

        // Buổi cuối vượt số dư: ví xuống âm, lại bị khoá.
        wallets.chargeFee(TalentPlacement.builder().id(s.placement.getId()).rootPartnerId(s.root.getId())
                .sessionFee(4_000_000).feePoints(500).currencyCode("VND").build(), s.taught().getId());
        assertThat(s.balance()).isNegative();
        assertThatThrownBy(() -> guard.assertCanSpend(s.root.getId())).isInstanceOf(BusinessException.class);

        ReflectionTestUtils.setField(policy, "enabled", false);
        guard.assertCanSpend(s.root.getId());
    }

    @Test
    @DisplayName("Cờ pháp lý tắt: không cho tạo đơn nạp và không mở placement")
    void legalHoldBlocksTopUpAndPlacement() {
        ReflectionTestUtils.setField(policy, "enabled", false);
        Setup s = new Setup();

        assertThatThrownBy(() -> subscriptions.prepareTalentWalletCheckout(s.root, 500_000, "TWL-" + uid(), null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("TALENT_WALLET_LEGAL_HOLD"));
        assertThatThrownBy(() -> placements.place(s.root.getId(),
                teacherRepository.findById(s.teacher).orElseThrow(), s.clazz.getId(), 200_000, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Giao lớp: gán gia sư vào lớp và buổi sắp tới, mở placement với lương buổi và số Point đã chụp")
    void placementAssignsTheTutorAndSnapshotsThePrice() {
        Setup s = new Setup();
        Integer newcomer = teacherIdOf(teacherOf(s.root));
        LocalDate today = supportClock.today(s.root.getId());
        ClassSchedule upcoming = scheduleOf(s.clazz, s.teacher, s.root.getId());
        upcoming.setDate(today.plusDays(2));
        classScheduleRepository.save(upcoming);

        TalentPlacement p = placements.place(s.root.getId(), teacherRepository.findById(newcomer).orElseThrow(),
                s.clazz.getId(), 200_000, null);

        assertThat(p.getSessionFee()).isEqualTo(200_000);
        assertThat(p.getFeePoints()).isEqualTo(15);
        assertThat(p.feePerSession()).isEqualTo(15_000);
        assertThat(p.getCurrencyCode()).isEqualTo("VND");
        assertThat(classRepository.findById(s.clazz.getId()).orElseThrow().getTeacherId()).isEqualTo(newcomer);
        assertThat(classScheduleRepository.findById(upcoming.getId()).orElseThrow().getTeacherId()).isEqualTo(newcomer);
        assertThatThrownBy(() -> placements.place(s.root.getId(), teacherRepository.findById(newcomer).orElseThrow(),
                s.clazz.getId(), 200_000, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Giao lớp: lớp của trung tâm khác bị từ chối")
    void placementRejectsAClassOfAnotherCenter() {
        Setup s = new Setup();
        Setup other = new Setup();

        assertThatThrownBy(() -> placements.place(s.root.getId(),
                teacherRepository.findById(s.teacher).orElseThrow(), other.clazz.getId(), 200_000, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Check-in: giáo viên không được xếp lịch bị từ chối, giáo viên đúng check-in bằng giờ máy chủ và bấm lại không nhân đôi")
    void checkInIsOnlyForTheAssignedTeacher() {
        Setup s = new Setup();
        Integer stranger = teacherIdOf(teacherOf(s.root));
        ClassSchedule cs = openAllDay(scheduleOf(s.clazz, s.teacher, s.root.getId()), s.root);
        LocalDateTime clientClaim = LocalDateTime.of(2020, 1, 1, 8, 0);

        assertThatThrownBy(() -> attendance.teacherCheckInWithPhoto(cs.getId(), stranger, clientClaim, null))
                .isInstanceOf(ForbiddenException.class);

        assertThatThrownBy(() -> attendance.teacherCheckInWithPhoto(cs.getId(), s.teacher, clientClaim, null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("CHECKIN_PHOTO_REQUIRED"));
        assertThatThrownBy(() -> attendance.teacherCheckIn(cs.getId(), s.teacher))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("CHECKIN_PHOTO_REQUIRED"));

        CheckIn first = attendance.teacherCheckInWithPhoto(cs.getId(), s.teacher, clientClaim, photo());
        CheckIn again = attendance.teacherCheckInWithPhoto(cs.getId(), s.teacher, clientClaim, photo());

        assertThat(again.getId()).isEqualTo(first.getId());
        assertThat(first.getCheckInTime()).isAfter(LocalDateTime.of(2024, 1, 1, 0, 0));
        assertThat(first.getPhotoUrl()).isEqualTo("check-ins/test.png");
        assertThat(checkInRepository.findByScheduleId(cs.getId())).isPresent();
    }

    @Test
    @DisplayName("Check-in: dòng của giáo viên khác đã có sẵn thì báo lỗi, không trả lại như của mình")
    void anotherTeachersCheckInIsNotHandedBack() {
        Setup s = new Setup();
        Integer stranger = teacherIdOf(teacherOf(s.root));
        ClassSchedule cs = openAllDay(scheduleOf(s.clazz, s.teacher, s.root.getId()), s.root);
        checkInRepository.save(CheckIn.builder().scheduleId(cs.getId()).teacherId(stranger).build());

        assertThatThrownBy(() -> attendance.teacherCheckInWithPhoto(cs.getId(), s.teacher, null, null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("CHECKIN_ALREADY_RECORDED"));
    }

    @Test
    @DisplayName("Check-in: DB không cho hai dòng cùng một buổi")
    void databaseRejectsADuplicateCheckIn() {
        Setup s = new Setup();
        ClassSchedule cs = scheduleOf(s.clazz, s.teacher, s.root.getId());
        checkInRepository.save(CheckIn.builder().scheduleId(cs.getId()).teacherId(s.teacher).build());

        assertThatThrownBy(() -> checkInRepository.saveAndFlush(
                CheckIn.builder().scheduleId(cs.getId()).teacherId(s.teacher).build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Kết thúc hợp tác: gỡ gia sư khỏi lớp và buổi sắp tới, giữ buổi đã dạy, gọi lại là no-op")
    void endingAPlacementUnassignsUpcomingSessionsOnly() {
        Setup s = new Setup().placed();
        LocalDate today = supportClock.today(s.root.getId());
        ClassSchedule past = s.taught();
        ClassSchedule upcoming = scheduleOf(s.clazz, s.teacher, s.root.getId());
        upcoming.setDate(today.plusDays(3));
        classScheduleRepository.save(upcoming);

        TalentPlacement ended = placements.end(s.root.getId(), s.placement.getId());
        TalentPlacement again = placements.end(s.root.getId(), s.placement.getId());

        assertThat(ended.getEndedAt()).isNotNull();
        // Gọi lại không đổi thời điểm kết thúc đã lưu (so với bản đọc lại từ DB, tránh lệch độ chính xác nano/micro giây).
        assertThat(again.getEndedAt()).isEqualTo(placementRepository.findById(s.placement.getId()).orElseThrow().getEndedAt());
        assertThat(classRepository.findById(s.clazz.getId()).orElseThrow().getTeacherId()).isNull();
        assertThat(classScheduleRepository.findById(upcoming.getId()).orElseThrow().getTeacherId()).isNull();
        assertThat(classScheduleRepository.findById(past.getId()).orElseThrow().getTeacherId()).isEqualTo(s.teacher);
        // Buổi đã dạy trước khi kết thúc vẫn bị tính phí.
        wallets.creditTopUp(s.topUpInvoice(500_000));
        assertThat(sweep.sweep()).isEqualTo(1);
    }

    @Test
    @DisplayName("Kết thúc hợp tác: không kết thúc được placement của trung tâm khác")
    void endingAPlacementOfAnotherCenterIsRejected() {
        Setup mine = new Setup().placed();
        Setup other = new Setup().placed();

        assertThatThrownBy(() -> placements.end(mine.root.getId(), other.placement.getId()))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class);
        assertThat(placementRepository.findById(other.placement.getId()).orElseThrow().getEndedAt()).isNull();
        assertThat(placements.list(mine.root.getId())).extracting(r -> r.id()).containsExactly(mine.placement.getId());
    }

    @Test
    @DisplayName("Đối soát: ví khớp sổ thì sạch, số dư bị sửa tay ngoài service thì bị báo")
    void reconciliationFlagsAWalletThatDriftedFromItsLedger() {
        Setup s = new Setup().placed();
        wallets.creditTopUp(s.topUpInvoice(500_000));
        Integer walletId = walletRepository.findByRootPartnerId(s.root.getId()).orElseThrow().getId();
        assertThat(reconcileJob.reconcile()).doesNotContain(walletId);

        TalentWallet wallet = walletRepository.findById(walletId).orElseThrow();
        wallet.setBalance(wallet.getBalance() + 1);
        walletRepository.save(wallet);

        assertThat(reconcileJob.reconcile()).contains(walletId);
    }

    @Test
    @DisplayName("Check-in: ngoài cửa sổ (trước 30 phút so với giờ học, hoặc sau khi hết buổi) bị từ chối ở máy chủ")
    void checkInOutsideTheWindowIsRejected() {
        Setup s = new Setup();
        LocalDate today = supportClock.today(s.root.getId());
        ClassSchedule tomorrow = scheduleOf(s.clazz, s.teacher, s.root.getId());
        tomorrow.setDate(today.plusDays(1));
        classScheduleRepository.save(tomorrow);
        ClassSchedule ended = scheduleOf(s.clazz, s.teacher, s.root.getId());
        ended.setDate(today.minusDays(1));
        classScheduleRepository.save(ended);

        for (ClassSchedule cs : List.of(tomorrow, ended)) {
            assertThatThrownBy(() -> attendance.teacherCheckInWithPhoto(cs.getId(), s.teacher, null, null))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo("CHECKIN_WINDOW_CLOSED"));
            assertThatThrownBy(() -> attendance.teacherCheckIn(cs.getId(), s.teacher)).isInstanceOf(BusinessException.class);
        }
        assertThat(checkInRepository.existsByScheduleId(tomorrow.getId())).isFalse();
    }

    @Test
    @DisplayName("Đổi giáo viên của buổi đã tính phí: trả phí về ví; đổi sang chính gia sư đó hoặc buổi chưa tính phí thì không")
    void reassigningAChargedSessionReturnsTheFee() {
        Setup s = new Setup().placed();
        wallets.creditTopUp(s.topUpInvoice(500_000));
        ClassSchedule charged = s.taught();
        sweep.sweep();
        assertThat(s.balance()).isEqualTo(490_000);
        Integer other = teacherIdOf(teacherOf(s.root));

        assertThat(wallets.reverseFeeIfTeacherChanged(charged.getId(), s.teacher)).isNull();
        assertThat(s.balance()).isEqualTo(490_000);
        assertThat(wallets.reverseFeeIfTeacherChanged(scheduleOf(s.clazz, s.teacher, s.root.getId()).getId(), other)).isNull();

        wallets.reverseFeeIfTeacherChanged(charged.getId(), other);
        wallets.reverseFeeIfTeacherChanged(charged.getId(), other);
        assertThat(s.balance()).isEqualTo(500_000);
        assertThat(s.entries(TalentWalletEntryType.FEE_REVERSAL)).isEqualTo(1);
    }

    @Test
    @DisplayName("Thời hạn tính phí: mặc định 12 tháng, đặt 0 thì không hạn")
    void feeDurationDefaultsToTwelveMonthsAndCanBeUnlimited() {
        Setup limited = new Setup();
        Integer t1 = teacherIdOf(teacherOf(limited.root));
        TalentPlacement p = placements.place(limited.root.getId(), teacherRepository.findById(t1).orElseThrow(),
                limited.clazz.getId(), 200_000, null);
        assertThat(p.getValidTo()).isEqualTo(p.getValidFrom().plusMonths(12));

        ReflectionTestUtils.setField(policy, "feeMonths", 0);
        try {
            Setup unlimited = new Setup();
            Integer t2 = teacherIdOf(teacherOf(unlimited.root));
            TalentPlacement open = placements.place(unlimited.root.getId(), teacherRepository.findById(t2).orElseThrow(),
                    unlimited.clazz.getId(), 200_000, null);
            assertThat(open.getValidTo()).isNull();
        } finally {
            ReflectionTestUtils.setField(policy, "feeMonths", 12);
        }
    }

    @Test
    @DisplayName("Hạn mức nạp: dưới mức tối thiểu hoặc trên mức tối đa bị từ chối; ngưỡng nhắc thấp hơn mức nạp tối thiểu")
    void topUpLimitsAreConsistent() {
        assertThat(policy.minTopUp("VND")).isEqualTo(200_000);
        assertThat(policy.maxTopUp("VND")).isEqualTo(10_000_000);
        assertThat(policy.minTopUp("USD")).isEqualTo(1_000);
        assertThat(policy.maxTopUp("USD")).isEqualTo(50_000);
        for (String currency : List.of("VND", "USD")) {
            assertThat(policy.lowBalanceThreshold(currency)).isLessThan(policy.minTopUp(currency));
            assertThat(policy.minTopUp(currency)).isLessThan(policy.maxTopUp(currency));
        }
    }

    @Test
    @DisplayName("Màn check-in giáo viên: trung tâm thấy từng lần check-in của mình, không thấy của trung tâm khác")
    void centerSeesOnlyItsOwnTeacherCheckIns() {
        Setup mine = new Setup();
        Setup other = new Setup();
        ClassSchedule own = mine.taught();
        ClassSchedule foreign = other.taught();
        LocalDate today = supportClock.today(mine.root.getId());

        var rows = reports.teacherCheckIns(ownerUserOf(mine.root), today.minusDays(1), today.plusDays(1));

        assertThat(rows).extracting(r -> r.scheduleId()).contains(own.getId()).doesNotContain(foreign.getId());
        assertThat(rows.stream().filter(r -> r.scheduleId().equals(own.getId())).findFirst().orElseThrow().teacherName())
                .isNotBlank();
    }

    @Test
    @DisplayName("Check-out: phải check-in trước, chỉ giáo viên được xếp lịch, bắt buộc ảnh, giờ do máy chủ ghi và gọi lại giữ giờ đầu")
    void checkOutNeedsACheckInAndKeepsTheFirstTime() {
        openCheckInAnyTime();
        Setup s = new Setup();
        Integer stranger = teacherIdOf(teacherOf(s.root));
        ClassSchedule cs = endingIn(scheduleOf(s.clazz, s.teacher, s.root.getId()), s.root, 5);

        assertThatThrownBy(() -> attendance.teacherCheckOut(cs.getId(), s.teacher, photo()))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("CHECKOUT_NEEDS_CHECKIN"));
        attendance.teacherCheckInWithPhoto(cs.getId(), s.teacher, null, photo());
        assertThatThrownBy(() -> attendance.teacherCheckOut(cs.getId(), stranger, photo())).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> attendance.teacherCheckOut(cs.getId(), s.teacher, null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("CHECKOUT_PHOTO_REQUIRED"));

        CheckIn out = attendance.teacherCheckOut(cs.getId(), s.teacher, photo());
        CheckIn again = attendance.teacherCheckOut(cs.getId(), s.teacher, photo());

        assertThat(out.getCheckOutTime()).isNotNull();
        assertThat(out.getCheckOutTime()).isAfterOrEqualTo(out.getCheckInTime());
        assertThat(out.getCheckOutPhotoUrl()).isEqualTo("check-ins/test.png");
        assertThat(again.getCheckOutTime()).isEqualTo(
                checkInRepository.findByScheduleId(cs.getId()).orElseThrow().getCheckOutTime());
    }

    @Test
    @DisplayName("Check-out: chỉ mở từ 10 phút trước giờ kết thúc tới 2 giờ sau; ngoài khoảng đó máy chủ từ chối")
    void checkOutOnlyNearTheEnd() {
        openCheckInAnyTime();
        Setup s = new Setup();
        ClassSchedule early = endingIn(scheduleOf(s.clazz, s.teacher, s.root.getId()), s.root, 40);
        attendance.teacherCheckInWithPhoto(early.getId(), s.teacher, null, photo());
        assertThatThrownBy(() -> attendance.teacherCheckOut(early.getId(), s.teacher, photo()))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("CHECKOUT_NOT_OPEN"));

        // Check-in cũ (trước khi có cửa sổ check-out) của buổi đã kết thúc hơn 2 giờ.
        ClassSchedule late = endingIn(scheduleOf(s.clazz, s.teacher, s.root.getId()), s.root, -180);
        checkInRepository.save(CheckIn.builder().scheduleId(late.getId()).teacherId(s.teacher)
                .checkInTime(supportClock.now(s.root.getId()).minusHours(4)).build());
        assertThatThrownBy(() -> attendance.teacherCheckOut(late.getId(), s.teacher, photo()))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("CHECKOUT_WINDOW_CLOSED"));
    }
}
