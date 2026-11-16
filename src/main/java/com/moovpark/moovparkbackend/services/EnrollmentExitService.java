package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.ExitRequest;
import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.ExitResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.EnrollmentExit;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.enums.EnrollmentExitType;
import com.moovpark.moovparkbackend.models.enums.ExitOutcome;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.EnrollmentExitRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.services.EnrollmentChangeService.ExitFacts;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Rút lớp giữa chừng với kết quả tiền rõ ràng (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6).
 *
 * <p>Mặc định KHÔNG hoàn tiền: học viên rời lớp, buổi còn lại ghi {@code FORFEIT}, doanh thu giữ nguyên. Khi nhân viên chọn
 * trả lại một phần — tín dụng học phí riêng của học viên hoặc ghi nhận đã hoàn ngoài hệ thống — doanh thu chỉ bị đảo ĐÚNG số
 * đó ({@code ENROLLMENT_REFUND}). Nền tảng không đẩy tiền về qua cổng.</p>
 *
 * <p>Quyền: ai cũng chọn được "không hoàn". Lễ tân / học vụ cho tín dụng tới mức gợi ý của {@link EnrollmentExitPolicy};
 * vượt mức gợi ý và "đã hoàn ngoài hệ thống" chỉ chủ trung tâm. Mọi lần rút để lại một dòng {@code enrollment_exits}.</p>
 *
 * <p>Trung tâm huỷ lớp là ca riêng: phụ huynh chọn chuyển lớp hoặc hoàn phần chưa học qua
 * {@link ClassCancellationChoiceService}. Không tự cấp tín dụng học phí thay cho quyết định đó.</p>
 *
 * <p>Đường {@code RegistrationService.cancelConfirmed} (đảo toàn bộ doanh thu) chỉ còn dùng cho đơn nhập nhầm chưa học buổi
 * nào — {@link #assertFullReversalAllowed} chặn dùng nó để lách luật khi học viên đã học.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EnrollmentExitService {

    private final EnrollmentChangeService changeService;
    private final EnrollmentExitRepository exitRepository;
    private final SessionLedgerService sessionLedgerService;
    private final RegistrationService registrationService;
    private final RegistrationRequestRepository registrationRepository;
    private final RevenueLedgerService revenueLedgerService;
    private final TuitionCreditService tuitionCreditService;
    private final EnrollmentService enrollmentService;
    private final SeatWaitlistService seatWaitlistService;
    private final EnrollmentNotifier notifier;
    private final MakeupService makeupService;

    @Transactional
    public ExitResult exit(ExitRequest request, Integer rootTenantId, Integer branchId, Integer actorUserId, boolean owner) {
        ExitFacts facts = changeService.lockedExitFacts(request.studentId(), request.classId(), rootTenantId, branchId);
        if (facts.clazz().getCancellationStartedAt()!=null) throw new BusinessException("CANCELLATION_CHOICE_REQUIRED","Use the guardian's class cancellation choice.");
        BigDecimal amount = validatedAmount(request, facts, owner);
        Executed done = execute(facts, EnrollmentExitType.WITHDRAWN, request.outcome(), amount, request.reason().strip(),
                blankToNull(request.externalRef()), rootTenantId, actorUserId);
        notifyWithdrawn(facts, request.outcome(), done, rootTenantId);
        return done.result();
    }

    /** Compatibility entry point for old callers; automatic compensation fails closed after Q13. */
    @Transactional
    public ExitResult exitForCenterCancellation(Integer studentId, Integer classId, Integer rootTenantId,
                                                Integer actorUserId, String reason) {
        throw new BusinessException("CANCELLATION_CHOICE_REQUIRED","Automatic cancellation credit is disabled; the guardian must choose transfer or refund.");
    }

    @Transactional
    public ExitResult refundForCenterCancellation(Integer student,Integer clazz,Integer root,Integer actor,
            String reference,Integer choiceId,BigDecimal expectedAmount,int expectedSessions) {
        if (reference==null || reference.isBlank() || reference.length()>200) {
            throw new BusinessException("REFUND_EVIDENCE_REQUIRED","Enter the outside refund receipt reference (maximum 200 characters).");
        }
        var facts=changeService.lockedExitFacts(student,clazz,root,null);
        if (!facts.clazz().isCancellationPending()) throw new BusinessException("CLASS_NOT_CANCELLING","The class is not awaiting cancellation.");
        BigDecimal amount=centerCancelAmount(facts);
        if (amount.compareTo(expectedAmount)!=0 || facts.remaining()!=expectedSessions) {
            throw new BusinessException("CANCELLATION_QUOTE_CHANGED","Reconcile changed session balances before recording the agreed refund.");
        }
        var done=execute(facts,EnrollmentExitType.CENTER_CANCELLED,ExitOutcome.REFUNDED_OUTSIDE,amount,
                facts.clazz().getCancellationReason(),reference.strip(),root,actor,choiceId);
        notifyWithdrawn(facts,ExitOutcome.REFUNDED_OUTSIDE,done,root);
        return done.result();
    }

    /**
     * TC-B-05: người giám hộ chọn tín dụng học phí cho phần buổi còn lại khi trung tâm hủy lớp. Cùng cơ chế rút lớp
     * {@link ExitOutcome#TUITION_CREDIT} (doanh thu đảo đúng phần còn lại, tín dụng cấp vào ví học phí của học viên),
     * nhưng không cần chứng từ hoàn tiền ngoài hệ thống.
     */
    @Transactional
    public ExitResult creditForCenterCancellation(Integer student,Integer clazz,Integer root,Integer actor,
            Integer choiceId,BigDecimal expectedAmount,int expectedSessions) {
        var facts=changeService.lockedExitFacts(student,clazz,root,null);
        if (!facts.clazz().isCancellationPending()) throw new BusinessException("CLASS_NOT_CANCELLING","The class is not awaiting cancellation.");
        BigDecimal amount=centerCancelAmount(facts);
        if (amount.compareTo(expectedAmount)!=0 || facts.remaining()!=expectedSessions) {
            throw new BusinessException("CANCELLATION_QUOTE_CHANGED","Reconcile changed session balances before crediting the agreed amount.");
        }
        var done=execute(facts,EnrollmentExitType.CENTER_CANCELLED,ExitOutcome.TUITION_CREDIT,amount,
                facts.clazz().getCancellationReason(),null,root,actor,choiceId);
        notifyWithdrawn(facts,ExitOutcome.TUITION_CREDIT,done,root);
        return done.result();
    }

    /** Kết quả {@link #execute}: kết quả trả ra ngoài và đồng tiền của khoản tín dụng (null nếu không có tín dụng). */
    private record Executed(ExitResult result, String creditCurrency) {}

    private Executed execute(ExitFacts facts, EnrollmentExitType type, ExitOutcome outcome, BigDecimal requested,
                             String reason, String externalRef, Integer rootTenantId, Integer actorUserId) {
        return execute(facts,type,outcome,requested,reason,externalRef,rootTenantId,actorUserId,null);
    }

    private Executed execute(ExitFacts facts,EnrollmentExitType type,ExitOutcome outcome,BigDecimal requested,
            String reason,String externalRef,Integer rootTenantId,Integer actorUserId,Integer choiceId) {
        Integer studentId = facts.enrollment().getStudentId();
        Integer classId = facts.clazz().getId();
        BigDecimal amount = requested;
        if (outcome==ExitOutcome.WALLET_CREDIT) outcome=ExitOutcome.TUITION_CREDIT;

        EnrollmentExit exit = exitRepository.save(EnrollmentExit.builder()
                .cancellationChoiceId(choiceId).partnerId(facts.clazz().getPartnerId())
                .studentId(studentId)
                .classId(classId)
                .registrationRequestId(facts.registration() == null ? null : facts.registration().getId())
                .exitType(type)
                .outcome(outcome)
                .totalSessions(facts.total())
                .usedSessions(facts.used())
                .paidAmount(facts.paid())
                .suggestedAmount(facts.suggestion().amount())
                .suggestedRule(facts.suggestion().rule().name())
                .amountReturned(amount)
                .reason(reason)
                .externalRef(externalRef)
                .actorUserId(actorUserId)
                .build());

        String currency = outcome==ExitOutcome.TUITION_CREDIT ? facts.currency() : null;

        // Buổi còn lại mất quyền dùng TRƯỚC khi khoá thẻ (khoá thẻ làm thẻ không còn "sống" để tìm).
        exit.setForfeitedSessions(sessionLedgerService.forfeitRemaining(
                studentId, classId, "Withdrawn: " + reason, actorUserId, exit.getId()));

        if (facts.registration() != null) {
            registrationService.cancelConfirmedKeepingRevenue(
                    facts.registration().getId(), facts.registration().getPartnerId(), reason);
        } else {
            enrollmentService.withdraw(studentId, classId, reason, actorUserId);
        }
        changeService.lockKeys(studentId, classId, MoovPassKey.REVOKE_REASON_WITHDRAWN);
        makeupService.cancelLiveRights(studentId, classId);

        if (amount.signum() > 0) {
            var sources = amount.compareTo(facts.remainingValue()) <= 0 ? facts.remainingLots() : facts.acquiredLots();
            if (outcome==ExitOutcome.TUITION_CREDIT) {
                var funding=revenueLedgerService.recordSessionLotCredit(sources,amount,exit.getId(),reason);
                tuitionCreditService.issueExit(rootTenantId,studentId,exit.getId(),currency,amount,funding,actorUserId);
            } else {
                revenueLedgerService.recordSessionLotRefund(sources, amount, exit.getId(), reason);
            }
        }
        exitRepository.save(exit);
        // Flush settlement snapshots before the caller marks immutable guardian consent resolved.
        if (choiceId!=null) exitRepository.flush();
        seatWaitlistService.offerFreeSeats(classId);

        log.info("Enrollment exit: id={}, type={}, student={}, class={}, outcome={}, returned={}, forfeitedSessions={}",
                exit.getId(), type, studentId, classId, outcome, amount, exit.getForfeitedSessions());
        return new Executed(new ExitResult(exit.getId(), studentId, classId, outcome.name(),
                amount, exit.getForfeitedSessions()), currency);
    }

    /** 100% giá trị các phần lô chưa học; không lấy giá bình quân và không yêu cầu đơn của lớp đích. */
    private BigDecimal centerCancelAmount(ExitFacts facts) {
        assertPriced(facts);
        return EnrollmentExitPolicy.roundMoney(facts.remainingValue(), facts.currency());
    }

    private void assertPriced(ExitFacts facts) {
        if (!facts.lotPricingComplete()) {
            throw new BusinessException("SESSION_LOTS_UNPRICED",
                    "Historical session lots need pricing evidence or the card balance needs reconciliation before returning money.");
        }
    }

    /** Báo phụ huynh con đã rút lớp: đã học bao nhiêu và kết quả tiền. */
    private void notifyWithdrawn(ExitFacts facts, ExitOutcome outcome, Executed done, Integer rootTenantId) {
        String lang = notifier.languageOf(rootTenantId);
        String className = facts.clazz().getClassName() == null ? "" : facts.clazz().getClassName();
        Integer studentId = facts.enrollment().getStudentId();
        var title = ParentNotificationI18n.Key.ENROLLMENT_EXIT_TITLE;
        if (outcome == ExitOutcome.NO_REFUND) {
            notifier.toParentOf(studentId, rootTenantId, title, ParentNotificationI18n.Key.ENROLLMENT_EXIT_NO_REFUND_BODY,
                    className, facts.used(), facts.total());
            return;
        }
        if (outcome == ExitOutcome.WALLET_CREDIT || outcome == ExitOutcome.TUITION_CREDIT) {
            String money = ParentNotificationI18n.formatMoney(done.result().amountReturned(), done.creditCurrency(), lang);
            notifier.toParentOf(studentId, rootTenantId, title, ParentNotificationI18n.Key.ENROLLMENT_EXIT_CREDIT_BODY,
                    className, facts.used(), facts.total(), money);
        } else {
            // Hoàn ngoài hệ thống: hệ thống không biết đồng tiền đã hoàn nên không nêu số tiền.
            notifier.toParentOf(studentId, rootTenantId, title, ParentNotificationI18n.Key.ENROLLMENT_EXIT_REFUNDED_BODY,
                    className, facts.used(), facts.total());
        }
    }

    /**
     * Huỷ đơn đã vào lớp bằng đường ĐẢO TOÀN BỘ doanh thu chỉ hợp lệ khi học viên chưa học buổi nào (đơn nhập nhầm). Đã học
     * rồi thì phải đi qua {@link #exit} để doanh thu chỉ đảo đúng phần trả lại.
     */
    @Transactional(readOnly = true)
    public void assertFullReversalAllowed(Integer registrationId) {
        var registration = registrationRepository.findById(registrationId).orElse(null);
        if (registration == null || registration.getStatus() != RegistrationStatus.CONFIRMED
                || registration.getStudentId() == null || registration.getClassId() == null) {
            return;
        }
        var current=changeService.enrollment(registration.getStudentId(),registration.getClassId());
        if (current.getClassEntity()!=null && current.getClassEntity().getCancellationStartedAt()!=null) {
            throw new BusinessException("CANCELLATION_CHOICE_REQUIRED","Use the guardian's class cancellation choice.");
        }
        if (current.getStatus()==com.moovpark.moovparkbackend.models.enums.EnrollmentStatus.WITHDRAWN
                || current.getEnrollmentTransferId()!=null
                || current.getRegistrationRequestId()!=null && !current.getRegistrationRequestId().equals(registrationId)) {
            throw new BusinessException("REGISTRATION_VALUE_TRANSFERRED","This registration no longer owns the session value. Use the current enrollment's withdraw flow.");
        }
        long consumed = sessionLedgerService.consumedSessions(registration.getStudentId(), registration.getClassId());
        int used = changeService.usedSessions(registration.getStudentId(), registration.getClassId());
        if (Math.max(consumed, used) > 0) {
            throw new BusinessException("ENROLLMENT_STARTED",
                    "This student has already attended sessions, so the whole payment cannot be cancelled. "
                            + "Use the withdraw flow and choose what to give back.");
        }
    }

    private BigDecimal validatedAmount(ExitRequest request, ExitFacts facts, boolean owner) {
        if (request.outcome() == ExitOutcome.NO_REFUND) {
            return BigDecimal.ZERO;
        }
        assertPriced(facts);
        BigDecimal amount = request.amount();
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessException("Enter the amount to give back.");
        }
        if (facts.paid().signum() <= 0) {
            throw new BusinessException("Nothing was collected for this class, so there is nothing to give back.");
        }
        if (amount.compareTo(facts.paid()) > 0) {
            throw new BusinessException("The amount cannot be more than the tuition collected (%s)."
                    .formatted(facts.paid().toPlainString()));
        }
        if (request.outcome() == ExitOutcome.REFUNDED_OUTSIDE && !owner) {
            throw new ForbiddenException("Only the school owner can record a refund made outside the system.");
        }
        if ((request.outcome() == ExitOutcome.WALLET_CREDIT || request.outcome() == ExitOutcome.TUITION_CREDIT) && !owner && amount.compareTo(facts.suggestion().amount()) > 0) {
            throw new ForbiddenException(
                    "Only the school owner can credit more than the suggested amount (%s).".formatted(
                            facts.suggestion().amount().toPlainString()));
        }
        BigDecimal rounded = EnrollmentExitPolicy.roundMoney(amount, facts.currency());
        if (rounded.compareTo(amount) != 0) throw new BusinessException("REFUND_AMOUNT_PRECISION", "Use the currency's smallest monetary unit.");
        return rounded;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
