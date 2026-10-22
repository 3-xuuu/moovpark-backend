package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.*;
import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.EnrollmentEvent;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.EnrollmentEventRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.SessionLedgerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thay đổi ghi danh do nhân viên thực hiện: bảo lưu, quay lại, chuyển lớp và xem trước nghỉ học
 * (docs/VONG_DOI_HOC_VIEN_PLAN.md L2, §4.3).
 *
 * <p>Mọi thay đổi đều là DI CHUYỂN SỐ BUỔI chứ không phải đổi tiền: buổi còn lại nằm ở thẻ (sổ buổi học), thẻ đi theo
 * học viên. Bảo lưu khoá thẻ; quay lại mở thẻ; chuyển lớp đổi lớp của thẻ và ghi TRANSFER_OUT / TRANSFER_IN triệt tiêu
 * nhau trên thẻ nên số dư theo thẻ không đổi.</p>
 *
 * <p>Nghỉ học chỉ có phần xem trước ở đây (số buổi đã dùng / còn lại, mức gợi ý theo {@link EnrollmentExitPolicy}); việc rút
 * lớp thật, phạt buổi còn lại và đảo doanh thu từng phần nằm ở {@link EnrollmentExitService}.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EnrollmentChangeService {

    private final StudentClassRepository studentClassRepository;
    private final ClassRepository classRepository;
    private final PartnerRepository partnerRepository;
    private final MoovPassKeyRepository keyRepository;
    private final SessionLedgerRepository ledgerRepository;
    private final RegistrationRequestRepository registrationRepository;
    private final InvoiceRepository invoiceRepository;
    private final EnrollmentExitPolicy exitPolicy;
    private final EnrollmentService enrollmentService;
    private final SeatWaitlistService seatWaitlistService;
    private final EnrollmentEventRepository eventRepository;
    private final StudentRepository studentRepository;
    private final EnrollmentNotifier notifier;
    private final MakeupService makeupService;
    private final AcademicPolicyService academicPolicies;
    private final TenantClock clock;
    private final EnrollmentTerms enrollmentTerms;
    private final SessionLedgerService sessionLedgerService;

    /** Hạn bảo lưu tối đa (ngày); 0 = không giới hạn. Tham số theo code cho tới khi có chính sách học vụ theo trung tâm. */
    @Value("${app.enrollment.freeze-max-days:90}")
    private int freezeMaxDays;

    /** Số lần bảo lưu tối đa mỗi ghi danh; 0 = không giới hạn. */
    @Value("${app.enrollment.freeze-max-times:1}")
    private int freezeMaxTimes;

    /** Bảo lưu hết hạn trong ngần này ngày thì đưa vào danh sách cần xử lý và nhắc phụ huynh. */
    static final int FREEZE_REMINDER_DAYS = 7;

    /** Bảo lưu: nhả chỗ, khoá thẻ (buổi còn lại giữ nguyên), mời người đầu hàng chờ. */
    @Transactional
    public EnrollmentChangeResult freeze(FreezeRequest request, Integer rootTenantId, Integer branchId,
                                         Integer actorUserId, boolean owner) {
        ClassEntity clazz = classInScope(request.classId(), rootTenantId, branchId);
        StudentClass sc = enrollment(request.studentId(), clazz.getId());
        if (sc.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new IllegalStateException("Only a student who is currently studying can be put on hold.");
        }
        LocalDate today = LocalDate.now();
        if (request.frozenUntil() != null && !request.frozenUntil().isAfter(today)) {
            throw new BusinessException("The hold end date must be in the future.");
        }
        LocalDate until = freezeEnd(request, clazz, rootTenantId, branchId, owner, today);
        enrollmentService.freeze(request.studentId(), clazz.getId(), until, request.reason(), actorUserId);
        int locked = lockKeys(request.studentId(), clazz.getId(), MoovPassKey.REVOKE_REASON_FROZEN);
        seatWaitlistService.offerFreeSeats(clazz.getId());
        log.info("Enrollment frozen: student={}, class={}, lockedPasses={}", request.studentId(), clazz.getId(), locked);
        EnrollmentChangeResult frozen = result(request.studentId(), clazz.getId(), null);
        notifier.toParentOf(request.studentId(), rootTenantId, ParentNotificationI18n.Key.ENROLLMENT_FROZEN_TITLE,
                ParentNotificationI18n.Key.ENROLLMENT_FROZEN_BODY, clazz.getClassName(),
                until == null ? "" : until.toString(), Math.max(0, frozen.sessionBalance()));
        return frozen;
    }

    /**
     * Hạn bảo lưu cuối cùng: không nhập thì lấy hạn tối đa; vượt hạn tối đa hoặc quá số lần cho phép thì chỉ chủ trung tâm
     * được đi tiếp, bắt buộc có lý do.
     */
    private LocalDate freezeEnd(FreezeRequest request, ClassEntity clazz, Integer rootTenantId, Integer branchId,
                                boolean owner, LocalDate today) {
        // A11-02/C3: giới hạn bảo lưu theo điều khoản lúc đăng ký của ghi danh này, không theo chính sách hiện hành.
        EnrollmentTerms.View terms = enrollmentTerms.of(request.studentId(), clazz.getId(), rootTenantId, branchId, clazz.getCourseId());
        int policyMaxDays = terms.intValue("freeze", "maxDays", freezeMaxDays);
        int policyMaxTimes = terms.intValue("freeze", "maxTimes", freezeMaxTimes);
        LocalDate until = request.frozenUntil();
        LocalDate latest = policyMaxDays > 0 ? today.plusDays(policyMaxDays) : null;
        if (until == null) until = latest;
        boolean tooLong = latest != null && until.isAfter(latest);
        int done = previousFreezes(request.studentId(), clazz.getId());
        boolean tooMany = policyMaxTimes > 0 && done >= policyMaxTimes;
        if (!tooLong && !tooMany) return until;

        String limit = tooMany
                ? "This enrollment has already been put on hold %d time(s); the limit is %d.".formatted(done, policyMaxTimes)
                : "A hold can last at most %d days (until %s).".formatted(policyMaxDays, latest);
        String code = tooMany ? "FREEZE_LIMIT_REACHED" : "FREEZE_TOO_LONG";
        if (request.limitOverrideReason() == null || request.limitOverrideReason().isBlank()) {
            throw new BusinessException(code, limit);
        }
        if (!owner) throw new ForbiddenException("Only the school owner can go over the hold limits.");
        log.warn("Hold limit overridden: student={}, class={}, until={}, reason={}", request.studentId(), clazz.getId(),
                until, request.limitOverrideReason());
        return until;
    }

    /** Số lần đã bảo lưu trong lần ghi danh hiện tại (đếm từ lần vào lớp / vào lại gần nhất). */
    private int previousFreezes(Integer studentId, Integer classId) {
        int count = 0;
        for (EnrollmentEvent e : eventRepository.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(studentId, classId)) {
            if (EnrollmentEvent.ENROLLED.equals(e.getEventType()) || EnrollmentEvent.RE_ENROLLED.equals(e.getEventType())) break;
            if (EnrollmentEvent.FROZEN.equals(e.getEventType())) count++;
        }
        return count;
    }

    /**
     * Học viên đang bảo lưu mà hạn hết trong {@value #FREEZE_REMINDER_DAYS} ngày tới hoặc đã quá hạn — nhân viên phải liên
     * hệ phụ huynh để quay lại, chuyển lớp hoặc cho nghỉ. Hết hạn KHÔNG tự huỷ ghi danh.
     */
    @Transactional(readOnly = true)
    public List<FrozenEnrollmentItem> frozenNeedingAttention(Integer rootTenantId, Integer branchId) {
        LocalDate today = LocalDate.now();
        List<FrozenEnrollmentItem> items = new java.util.ArrayList<>();
        for (StudentClass sc : studentClassRepository.findFrozenUntilOnOrBefore(today.plusDays(FREEZE_REMINDER_DAYS))) {
            ClassEntity clazz = classRepository.findById(sc.getClassId()).orElse(null);
            if (clazz == null) continue;
            Integer root = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
            if (!rootTenantId.equals(root) || (branchId != null && !branchId.equals(clazz.getPartnerId()))) continue;
            String name = studentRepository.findById(sc.getStudentId()).map(s -> s.getFullName()).orElse(null);
            items.add(new FrozenEnrollmentItem(sc.getStudentId(), name, sc.getClassId(), clazz.getClassName(),
                    sc.getFrozenUntil(), java.time.temporal.ChronoUnit.DAYS.between(today, sc.getFrozenUntil()),
                    sc.getStatusReason()));
        }
        return items;
    }

    /** Quay lại sau bảo lưu: phải còn chỗ (chủ trung tâm vượt được khi nhập lý do). */
    @Transactional
    public EnrollmentChangeResult unfreeze(UnfreezeRequest request, Integer rootTenantId, Integer branchId,
                                           Integer actorUserId, boolean owner) {
        ClassEntity clazz = classInScope(request.classId(), rootTenantId, branchId);
        StudentClass sc = enrollment(request.studentId(), clazz.getId());
        if (sc.getStatus() != EnrollmentStatus.FROZEN) {
            throw new IllegalStateException("This student is not on hold in this class.");
        }
        assertSeat(clazz, request.capacityOverrideReason(), owner);
        // Mốc bảo lưu phải đọc trước khi mở lại: reactivate() ghi đè statusChangedAt.
        java.time.LocalDate frozenFrom = sc.getStatusChangedAt() == null ? null
                : clock.toLocal(clazz.getPartnerId(), sc.getStatusChangedAt()).toLocalDate();
        enrollmentService.unfreeze(request.studentId(), clazz.getId(), actorUserId);
        restoreKeys(request.studentId(), clazz.getId(), MoovPassKey.REVOKE_REASON_FROZEN);
        makeupService.extendForFreeze(request.studentId(), clazz.getId(), frozenFrom, clock.today(clazz.getPartnerId()));
        return result(request.studentId(), clazz.getId(), null);
    }

    /**
     * Chuyển lớp: thẻ đổi sang lớp mới cùng số buổi còn lại; ghi danh lớp cũ → TRANSFERRED, lớp mới → ACTIVE. Khác
     * khoá/giá chênh lệch KHÔNG tự tính — nhân viên xử lý riêng (phiếu thu bổ sung) cho tới khi có chính sách học vụ.
     */
    @Transactional
    public EnrollmentChangeResult transfer(TransferRequest request, Integer rootTenantId, Integer branchId,
                                           Integer actorUserId, boolean owner) {
        if (request.fromClassId().equals(request.toClassId())) {
            throw new BusinessException("The new class must be different from the current class.");
        }
        ClassEntity from = classInScope(request.fromClassId(), rootTenantId, branchId);
        // Lớp đích có thể ở chi nhánh khác trong cùng chuỗi → chỉ cần cùng trung tâm mẹ.
        ClassEntity to = classInScope(request.toClassId(), rootTenantId, null);
        StudentClass sc = enrollment(request.studentId(), from.getId());
        if (sc.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new IllegalStateException("Only a student who is currently studying can be transferred.");
        }
        if (to.getClosedAt() != null) {
            throw new BusinessException("The new class is closed and no longer accepts students.");
        }
        if (studentClassRepository.findByStudentIdAndClassId(request.studentId(), to.getId())
                .map(e -> e.getStatus() == EnrollmentStatus.ACTIVE).orElse(false)) {
            throw new BusinessException("The student is already studying in the new class.");
        }
        assertSeat(to, request.capacityOverrideReason(), owner);

        int moved = moveKeys(request.studentId(), from.getId(), to.getId(), request.reason(), actorUserId);
        String reason = "Transferred to class " + to.getClassName()
                + (request.reason() == null || request.reason().isBlank() ? "" : ": " + request.reason().strip());
        enrollmentService.transferOut(request.studentId(), from.getId(), reason, actorUserId);
        makeupService.cancelLiveRights(request.studentId(), from.getId());
        enrollmentService.enroll(request.studentId(), to.getId(), null, actorUserId);
        seatWaitlistService.offerFreeSeats(from.getId());
        log.info("Enrollment transferred: student={}, {} -> {}, movedSessions={}",
                request.studentId(), from.getId(), to.getId(), moved);
        notifier.toParentOf(request.studentId(), rootTenantId, ParentNotificationI18n.Key.ENROLLMENT_TRANSFERRED_TITLE,
                ParentNotificationI18n.Key.ENROLLMENT_TRANSFERRED_BODY, from.getClassName(), to.getClassName(), moved);
        return result(request.studentId(), to.getId(), moved);
    }

    /** Thẻ theo buổi còn tính của (học viên, lớp): bỏ thẻ đã khoá hẳn vì huỷ đơn; thẻ khoá vì bảo lưu / rút vẫn tính. */
    private List<MoovPassKey> enrollmentKeys(Integer studentId, Integer classId) {
        return keyRepository.findByStudentId(studentId).stream()
                .filter(k -> k.getPassType() == 3 && classId.equals(k.getClassId()) && !isCancelledForGood(k))
                .toList();
    }

    /** Số buổi đã dùng = tổng buổi đã bán − buổi còn lại, trên các thẻ còn tính của (học viên, lớp). */
    @Transactional(readOnly = true)
    int usedSessions(Integer studentId, Integer classId) {
        List<MoovPassKey> keys = enrollmentKeys(studentId, classId);
        return Math.max(0, keys.stream().mapToInt(MoovPassKey::getTotalSessions).sum()
                - keys.stream().mapToInt(MoovPassKey::getRemainingSessions).sum());
    }

    /**
     * Số liệu của một lần rút lớp, tính từ thẻ, đơn đã thu và chính sách. Dùng chung cho xem trước và cho
     * {@link EnrollmentExitService}.
     *
     * @param registration đơn CONFIRMED của lần ghi danh này; null khi học viên được xếp lớp trực tiếp (không có khoản thu)
     */
    record ExitFacts(ClassEntity clazz, StudentClass enrollment, RegistrationRequest registration,
                     int total, int used, int remaining, BigDecimal paid, BigDecimal perSession,
                     EnrollmentExitPolicy.Suggestion suggestion, int paidSessions, int paidRemaining,
                     List<Integer> keyIds, BigDecimal remainingValue, String currency, boolean lotPricingComplete,
                     List<SessionLotAccounting.Slice> remainingLots, List<SessionLotAccounting.Slice> acquiredLots) {}

    @Transactional
    ExitFacts lockedExitFacts(Integer studentId, Integer classId, Integer rootTenantId, Integer branchId) {
        classInScope(classId, rootTenantId, branchId);
        // Same card-before-enrollment order as transfer; serialize against top-ups and attendance consumption too.
        keyRepository.findLiveSessionKeysForUpdate(studentId, classId);
        studentClassRepository.findEnrollmentForUpdate(studentId, classId)
                .orElseThrow(() -> new ResourceNotFoundException("This student is not enrolled in the class."));
        return exitFacts(studentId, classId, rootTenantId, branchId);
    }

    @Transactional(readOnly = true)
    ExitFacts exitFacts(Integer studentId, Integer classId, Integer rootTenantId, Integer branchId) {
        ClassEntity clazz = classInScope(classId, rootTenantId, branchId);
        StudentClass sc = enrollment(studentId, clazz.getId());
        if (sc.getStatus() == EnrollmentStatus.WITHDRAWN) {
            throw new IllegalStateException("This student has already left the class.");
        }
        List<MoovPassKey> keys = enrollmentKeys(studentId, clazz.getId());
        int total = keys.stream().mapToInt(MoovPassKey::getTotalSessions).sum();
        int remaining = keys.stream().mapToInt(MoovPassKey::getRemainingSessions).sum();
        int used = Math.max(0, total - remaining);

        // Chỉ tính đơn CONFIRMED còn hiệu lực: đơn cũ đã huỷ (và đã đảo doanh thu lúc đó) không được cộng vào số đã thu.
        RegistrationRequest registration = registrationRepository.findByStudentId(studentId).stream()
                .filter(r -> clazz.getId().equals(r.getClassId()) && r.getStatus() == RegistrationStatus.CONFIRMED)
                .max(java.util.Comparator.comparing(RegistrationRequest::getId))
                .orElse(null);
        // "Đã thu" = hoá đơn đăng ký + mọi hoá đơn nạp thêm buổi gắn với thẻ của lần ghi danh này (A5-01). Trước đây chỉ
        // cộng hoá đơn đăng ký trong khi mẫu số là TỔNG buổi trên thẻ (gồm buổi nạp thêm) → giá mỗi buổi bị chia đôi.
        Map<Integer, Invoice> collected = new LinkedHashMap<>();
        if (registration != null) {
            invoiceRepository.findByRegistrationRequestIdIn(List.of(registration.getId()))
                    .forEach(i -> collected.put(i.getId(), i));
        }
        List<Integer> keyIds = keys.stream().map(MoovPassKey::getId).toList();
        if (!keyIds.isEmpty()) {
            invoiceRepository.findByMoovPassKeyIdIn(keyIds).forEach(i -> collected.put(i.getId(), i));
        }
        BigDecimal paid = BigDecimal.ZERO;
        for (Invoice invoice : collected.values()) {
            if (invoice.getStatus() == InvoiceStatus.CONFIRMED && invoice.getAmount() != null) {
                paid = paid.add(invoice.getAmount());
            }
        }
        var lots = sessionLedgerService.lotValue(studentId, classId, keyIds);
        boolean consistent = lots.balance() == remaining;
        boolean priced = lots.complete() && consistent && (!keyIds.isEmpty() || paid.signum() == 0)
                && (paid.signum() == 0 || lots.acquiredValue().signum() > 0);
        if (priced) {
            total = lots.acquiredSessions();
            used = Math.max(0, total - remaining);
        }
        // Unknown historic prices and card/ledger drift are explicit in the preview; positive refunds must wait for review.
        BigDecimal valuedPaid = lots.mixedCurrencies() ? BigDecimal.ZERO : priced ? lots.acquiredValue() : paid;
        EnrollmentTerms.View terms = enrollmentTerms.of(studentId, clazz.getId(), rootTenantId, branchId, clazz.getCourseId());
        var suggestion = priced
                ? exitPolicy.suggestLots(valuedPaid, lots.remainingValue(), lots.paidSessions(), used, lots.paidRemaining(), lots.currency(),
                    terms.intValue("withdrawal", "creditMinRemainingPercent", exitPolicy.defaultCreditMinRemainingPercent()),
                    terms.intValue("withdrawal", "adminFeePercent", exitPolicy.defaultAdminFeePercent()))
                : new EnrollmentExitPolicy.Suggestion(BigDecimal.ZERO, EnrollmentExitPolicy.Rule.PRICING_REVIEW_REQUIRED);
        return new ExitFacts(clazz, sc, registration, total, used, remaining, valuedPaid,
                exitPolicy.valuePerSession(lots.remainingValue(), lots.paidRemaining()), suggestion,
                lots.paidSessions(), lots.paidRemaining(), keyIds, lots.remainingValue(), lots.currency(), priced,
                lots.remainingLots(), lots.acquiredLots());
    }

    /**
     * Xem trước nghỉ học: số buổi đã dùng / còn lại, giá trị mỗi buổi và mức tín dụng hệ thống gợi ý theo chính sách
     * (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6). Chỉ tính, không ghi gì; hệ thống KHÔNG tự hoàn tiền qua cổng.
     */
    @Transactional(readOnly = true)
    public WithdrawPreview withdrawPreview(Integer studentId, Integer classId, Integer rootTenantId, Integer branchId) {
        ExitFacts f = exitFacts(studentId, classId, rootTenantId, branchId);
        return new WithdrawPreview(studentId, f.clazz().getId(), f.clazz().getClassName(), f.total(), f.used(),
                f.remaining(), f.paid(), f.perSession(), f.suggestion().amount(), f.suggestion().rule().name(),
                f.enrollment().getStatus(), f.remainingValue(), f.currency(), f.lotPricingComplete());
    }

    // ═════════════════════════ helpers ═════════════════════════

    /** Thẻ của (học viên, lớp) còn dùng được: bỏ thẻ đã khoá vì huỷ đơn (terminal). Thẻ khoá vì bảo lưu / rút vẫn tính. */
    boolean isCancelledForGood(MoovPassKey key) {
        return key.isRevoked()
                && !MoovPassKey.REVOKE_REASON_FROZEN.equals(key.getRevokedReason())
                && !MoovPassKey.REVOKE_REASON_WITHDRAWN.equals(key.getRevokedReason());
    }

    int lockKeys(Integer studentId, Integer classId, String reason) {
        List<MoovPassKey> keys = keyRepository.findLiveSessionKeysForUpdate(studentId, classId);
        keys.forEach(k -> k.revoke(reason));
        keyRepository.saveAll(keys);
        return keys.size();
    }

    private void restoreKeys(Integer studentId, Integer classId, String reason) {
        List<MoovPassKey> keys = keyRepository.findByStudentId(studentId).stream()
                .filter(k -> classId.equals(k.getClassId()) && k.getPassType() == 3
                        && k.isRevoked() && reason.equals(k.getRevokedReason()))
                .toList();
        keys.forEach(MoovPassKey::restore);
        keyRepository.saveAll(keys);
    }

    /**
     * Đổi lớp của thẻ (cả thẻ còn hiệu lực lẫn thẻ đang khoá vì bảo lưu) và ghi TRANSFER_OUT / TRANSFER_IN triệt tiêu
     * nhau trên chính thẻ đó → số dư theo thẻ không đổi, số dư theo lớp chuyển từ lớp cũ sang lớp mới.
     *
     * @return tổng số buổi còn lại đã chuyển
     */
    private int moveKeys(Integer studentId, Integer fromClassId, Integer toClassId, String reason, Integer actorUserId) {
        List<MoovPassKey> keys = keyRepository.findLiveSessionKeysForUpdate(studentId, fromClassId);
        int moved = 0;
        for (MoovPassKey key : keys) {
            int remaining = key.getRemainingSessions();
            if (remaining < 0) throw new BusinessException("SESSION_DEBT_TRANSFER", "Settle owed sessions before transferring this enrollment.");
            sessionLedgerService.transferClass(key, toClassId, reason, actorUserId);
            moved += remaining;
        }
        keyRepository.saveAll(keys);
        return moved;
    }

    /** Lớp đích phải còn chỗ: khoá lớp rồi đếm (đang học + giữ chỗ chờ tiền + lời mời hàng chờ). */
    private void assertSeat(ClassEntity clazz, String overrideReason, boolean owner) {
        ClassEntity locked = classRepository.findByIdForUpdate(clazz.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        Integer capacity = locked.getCapacity();
        if (capacity == null || capacity <= 0) return;
        long taken = seatWaitlistService.seatsTaken(locked.getId());
        if (taken < capacity) return;
        if (overrideReason != null && !overrideReason.isBlank()) {
            if (!owner) throw new ForbiddenException("Only the school owner can go over class capacity.");
            log.warn("Enrollment change over capacity {}/{} in class {} — reason: {}", taken, capacity,
                    locked.getId(), overrideReason);
            return;
        }
        throw new BusinessException("CLASS_FULL",
                "This class is full (%d of %d seats taken or reserved).".formatted(taken, capacity));
    }

    StudentClass enrollment(Integer studentId, Integer classId) {
        return studentClassRepository.findByStudentIdAndClassId(studentId, classId)
                .orElseThrow(() -> new ResourceNotFoundException("This student is not enrolled in the class."));
    }

    /** Lớp phải thuộc trung tâm của caller (và chi nhánh của caller nếu có). 404 để không lộ lớp tenant khác. */
    ClassEntity classInScope(Integer classId, Integer rootTenantId, Integer branchId) {
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        Integer root = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (!rootTenantId.equals(root) || (branchId != null && !branchId.equals(clazz.getPartnerId()))) {
            throw new ResourceNotFoundException("Class not found: " + classId);
        }
        return clazz;
    }

    private EnrollmentChangeResult result(Integer studentId, Integer classId, Integer movedSessions) {
        long balance = ledgerRepository.balanceOfEnrollment(studentId, classId);
        EnrollmentStatus status = studentClassRepository.findByStudentIdAndClassId(studentId, classId)
                .map(StudentClass::getStatus).orElse(null);
        return new EnrollmentChangeResult(studentId, classId, status, balance, movedSessions);
    }
}
