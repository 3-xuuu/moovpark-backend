package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.ExitRequest;
import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.TransferRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.SessionLedgerRepository;
import com.moovpark.moovparkbackend.services.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/** C2: receipt -> priced lot -> FIFO attendance -> transfer -> refund of the original revenue. */
class SessionLotsIT extends RoleAuditTestSupport {
    @Autowired com.moovpark.moovparkbackend.repositories.TuitionPlanRepository plans;
    @Autowired com.moovpark.moovparkbackend.repositories.ClassTuitionPlanRepository links;
    @Autowired SessionLedgerService ledger;
    @Autowired SessionLedgerRepository entries;
    @Autowired MoovPassKeyRepository keys;
    @Autowired InvoiceRepository invoices;
    @Autowired EnrollmentChangeService changes;
    @Autowired EnrollmentExitService exits;
    @Autowired RevenueLedgerService revenues;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private final class Setup {
        final Partner root = rootCenter("C2" + uid());
        final ClassEntity clazz = classOf(root);
        final Student student = studentOf(root, null);
        final RegistrationRequest registration;
        final MoovPassKey key;
        final Integer teacherId = teacherIdOf(teacherOf(root));
        Setup() {
            root.setCountry("VN"); partnerRepository.save(root);
            enrollStudent(student, clazz);
            registration = registrationRequestRepository.save(RegistrationRequest.builder()
                    .partnerId(root.getId()).classId(clazz.getId()).studentId(student.getId()).status(RegistrationStatus.CONFIRMED).build());
            var enrollment = studentClassRepository.findByStudentIdAndClassId(student.getId(), clazz.getId()).orElseThrow();
            enrollment.setRegistrationRequestId(registration.getId()); studentClassRepository.save(enrollment);
            var invoice = invoices.save(Invoice.builder().partnerId(root.getId()).registrationRequestId(registration.getId())
                    .amount(new BigDecimal("1000000")).status(InvoiceStatus.CONFIRMED).build());
            revenues.recordRegistrationRevenue(registration, invoice);
            key = keys.save(MoovPassKey.builder().studentId(student.getId()).classId(clazz.getId()).partnerId(root.getId())
                    .registrationRequestId(registration.getId()).passCategory(2).passType(3).durationDays(0)
                    .totalSessions(10).remainingSessions(10).keyCode("C2" + uid()).generatedAt(LocalDateTime.now()).build());
            ledger.recordPurchase(key, 10, "REGISTRATION", registration.getId(), null);
        }
        void topup() {
            key.addSessions(10); keys.save(key);
            ledger.recordPurchase(key, 10, "TOPUP_STAFF_PAID", key.getId(), null, new BigDecimal("3000000"), "VND");
            revenues.recordMoovPassTopUp(key, new BigDecimal("3000000"), "C2 paid topup", root.getId());
        }
        Integer consume() {
            var session = scheduleOf(clazz, teacherId, root.getId());
            ledger.applyAttendance(student.getId(), clazz.getId(), session.getId(), AttendanceStatus.PRESENT, null, null, "C2");
            return session.getId();
        }
    }

    @Test void previewUsesFifoAndCorrectionReturnsTheOldPrice() {
        Setup s = new Setup(); s.topup();
        Integer first = s.consume();
        for (int i = 0; i < 5; i++) s.consume();
        var preview = changes.withdrawPreview(s.student.getId(), s.clazz.getId(), s.root.getId(), null);
        assertThat(preview.lotPricingComplete()).isTrue();
        assertThat(preview.currencyCode()).isEqualTo("VND");
        assertThat(preview.remainingValue()).isEqualByComparingTo("3400000");
        assertThat(preview.suggestedCredit()).isEqualByComparingTo("3400000");
        ledger.applyAttendance(s.student.getId(), s.clazz.getId(), first, AttendanceStatus.LEAVE_APPROVED, null, null, "approved leave");
        assertThat(changes.withdrawPreview(s.student.getId(), s.clazz.getId(), s.root.getId(), null).remainingValue())
                .isEqualByComparingTo("3500000");
    }

    @Test void transferredSessionsKeepTheirMoneyAndRefundTheirOriginalSources() {
        Setup s = new Setup(); s.topup();
        for (int i = 0; i < 6; i++) s.consume();
        ClassEntity next = classOf(s.root);
        var plan=plans.save(TuitionPlan.builder().partnerId(s.root.getId()).name("C2 transfer")
                .chargeType(TuitionChargeType.ONE_TIME).price(new BigDecimal("3400000")).sessions(14).currencyCode("VND")
                .effectiveFrom(LocalDateTime.now()).build());
        links.save(ClassTuitionPlan.builder().classId(next.getId()).tuitionPlanId(plan.getId()).build());
        var quote=changes.transferPreview(s.student.getId(),s.clazz.getId(),next.getId(),plan.getId(),s.root.getId(),null);
        changes.transfer(new TransferRequest(s.student.getId(),s.clazz.getId(),next.getId(),"move",null,
                plan.getId(),quote.quoteHash(),null,null,null),s.root.getId(),null,null,true);
        var preview = changes.withdrawPreview(s.student.getId(), next.getId(), s.root.getId(), null);
        assertThat(preview.remainingValue()).isEqualByComparingTo("3400000");
        assertThat(preview.totalSessions()).isEqualTo(14);
        assertThat(preview.usedSessions()).isZero();
        var done = exits.exit(new ExitRequest(s.student.getId(), next.getId(), ExitOutcome.REFUNDED_OUTSIDE,
                new BigDecimal("3400000"), "moving away", "bank-1"), s.root.getId(), null, null, true);
        assertThat(done.amountReturned()).isEqualByComparingTo("3400000");
        BigDecimal reversed = jdbc.queryForObject("SELECT -SUM(gross_amount) FROM revenue_ledger WHERE source_type='ENROLLMENT_REFUND' AND source_ref_id=?",
                BigDecimal.class, done.exitId());
        assertThat(reversed).isEqualByComparingTo("3400000");
        assertThat(ledger.findKeysOutOfBalance()).noneMatch(row -> row[0].equals(s.key.getId()));
    }

    @Test void unpricedHistoryIsVisibleAndCannotProduceARefund() {
        Setup s = new Setup();
        s.key.addSessions(1); keys.save(s.key);
        ledger.recordPurchase(s.key, 1, "LEGACY_KEY", null, null);
        var preview = changes.withdrawPreview(s.student.getId(), s.clazz.getId(), s.root.getId(), null);
        assertThat(preview.lotPricingComplete()).isFalse();
        assertThat(preview.suggestedRule()).isEqualTo("PRICING_REVIEW_REQUIRED");
        assertThatThrownBy(() -> exits.exit(new ExitRequest(s.student.getId(),s.clazz.getId(),ExitOutcome.REFUNDED_OUTSIDE,
                new BigDecimal("100000"),"withdraw","receipt"),s.root.getId(),null,null,true))
                .isInstanceOf(BusinessException.class).hasMessageContaining("pricing evidence");
        assertThat(keys.findById(s.key.getId()).orElseThrow().isRevoked()).isFalse();
    }

    @Test void mixedCurrencyIsNotSummedIntoOneRefund() {
        Setup s = new Setup();
        s.key.addSessions(1); keys.save(s.key);
        ledger.recordPurchase(s.key, 1, "TOPUP_MANUAL", 77, null, new BigDecimal("50"), "USD");
        assertThat(changes.withdrawPreview(s.student.getId(), s.clazz.getId(), s.root.getId(), null).lotPricingComplete()).isFalse();
    }
}
