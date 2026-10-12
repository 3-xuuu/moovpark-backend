package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.ExitRequest;
import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.ExitResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.EnrollmentExit;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.PointTopup;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.EnrollmentExitType;
import com.moovpark.moovparkbackend.models.enums.ExitOutcome;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.EnrollmentExitRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.EnrollmentChangeService.ExitFacts;
import com.moovpark.moovparkbackend.services.points.PointTopupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Rút lớp giữa chừng với kết quả tiền rõ ràng (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6).
 *
 * <p>Mặc định KHÔNG hoàn tiền: học viên rời lớp, buổi còn lại ghi {@code FORFEIT}, doanh thu giữ nguyên. Khi nhân viên chọn
 * trả lại một phần — tín dụng vào ví điểm phụ huynh hoặc ghi nhận đã hoàn ngoài hệ thống — doanh thu chỉ bị đảo ĐÚNG số
 * đó ({@code ENROLLMENT_REFUND}). Nền tảng không đẩy tiền về qua cổng.</p>
 *
 * <p>Quyền: ai cũng chọn được "không hoàn". Lễ tân / học vụ cho tín dụng tới mức gợi ý của {@link EnrollmentExitPolicy};
 * vượt mức gợi ý và "đã hoàn ngoài hệ thống" chỉ chủ trung tâm. Mọi lần rút để lại một dòng {@code enrollment_exits}.</p>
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
    private final PointTopupService pointTopupService;
    private final EnrollmentService enrollmentService;
    private final SeatWaitlistService seatWaitlistService;
    private final StudentRepository studentRepository;

    @Transactional
    public ExitResult exit(ExitRequest request, Integer rootTenantId, Integer branchId, Integer actorUserId, boolean owner) {
        ExitFacts facts = changeService.exitFacts(request.studentId(), request.classId(), rootTenantId, branchId);
        BigDecimal amount = validatedAmount(request, facts, owner);
        String reason = request.reason().strip();

        EnrollmentExit exit = exitRepository.save(EnrollmentExit.builder()
                .partnerId(facts.clazz().getPartnerId())
                .studentId(request.studentId())
                .classId(facts.clazz().getId())
                .registrationRequestId(facts.registration() == null ? null : facts.registration().getId())
                .exitType(EnrollmentExitType.WITHDRAWN)
                .outcome(request.outcome())
                .totalSessions(facts.total())
                .usedSessions(facts.used())
                .paidAmount(facts.paid())
                .suggestedAmount(facts.suggestion().amount())
                .suggestedRule(facts.suggestion().rule().name())
                .amountReturned(amount)
                .reason(reason)
                .externalRef(blankToNull(request.externalRef()))
                .actorUserId(actorUserId)
                .build());

        // Tín dụng trước: nếu tổ hợp chưa bật ví điểm thì lỗi ngay, chưa đụng tới buổi hay đơn. Số tiền quy đổi thực tế có
        // thể nhỏ hơn số yêu cầu (làm tròn xuống theo mệnh giá điểm) — doanh thu chỉ đảo đúng số đã quy đổi.
        if (request.outcome() == ExitOutcome.WALLET_CREDIT) {
            Student student = studentRepository.findById(request.studentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
            if (student.getParentId() == null) {
                throw new BusinessException("This student has no parent account to receive the credit.");
            }
            PointTopup topup = pointTopupService.creditFromWithdrawal(rootTenantId, student.getParentId(), amount,
                    actorUserId, "Tín dụng rút lớp " + facts.clazz().getClassName() + ": " + reason);
            amount = topup.getAmount();
            exit.setPointTopupId(topup.getId());
            exit.setAmountReturned(amount);
        }

        // Buổi còn lại mất quyền dùng TRƯỚC khi khoá thẻ (khoá thẻ làm thẻ không còn "sống" để tìm).
        exit.setForfeitedSessions(sessionLedgerService.forfeitRemaining(
                request.studentId(), facts.clazz().getId(), "Withdrawn: " + reason, actorUserId, exit.getId()));

        if (facts.registration() != null) {
            registrationService.cancelConfirmedKeepingRevenue(
                    facts.registration().getId(), facts.registration().getPartnerId(), reason);
        } else {
            enrollmentService.withdraw(request.studentId(), facts.clazz().getId(), reason, actorUserId);
        }
        changeService.lockKeys(request.studentId(), facts.clazz().getId(), MoovPassKey.REVOKE_REASON_WITHDRAWN);

        if (amount.signum() > 0) {
            revenueLedgerService.recordEnrollmentRefund(facts.registration(), amount, exit.getId(), reason);
        }
        exitRepository.save(exit);
        seatWaitlistService.offerFreeSeats(facts.clazz().getId());

        log.info("Enrollment exit: id={}, student={}, class={}, outcome={}, returned={}, forfeitedSessions={}",
                exit.getId(), request.studentId(), facts.clazz().getId(), request.outcome(), amount,
                exit.getForfeitedSessions());
        return new ExitResult(exit.getId(), request.studentId(), facts.clazz().getId(), request.outcome().name(),
                amount, exit.getForfeitedSessions());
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
        BigDecimal amount = request.amount();
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessException("Enter the amount to give back.");
        }
        if (facts.paid().signum() <= 0 || facts.registration() == null) {
            throw new BusinessException("Nothing was collected for this class, so there is nothing to give back.");
        }
        if (amount.compareTo(facts.paid()) > 0) {
            throw new BusinessException("The amount cannot be more than the tuition collected (%s)."
                    .formatted(facts.paid().toPlainString()));
        }
        if (request.outcome() == ExitOutcome.REFUNDED_OUTSIDE && !owner) {
            throw new ForbiddenException("Only the school owner can record a refund made outside the system.");
        }
        if (request.outcome() == ExitOutcome.WALLET_CREDIT && !owner && amount.compareTo(facts.suggestion().amount()) > 0) {
            throw new ForbiddenException(
                    "Only the school owner can credit more than the suggested amount (%s).".formatted(
                            facts.suggestion().amount().toPlainString()));
        }
        return amount.setScale(2, RoundingMode.DOWN);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
