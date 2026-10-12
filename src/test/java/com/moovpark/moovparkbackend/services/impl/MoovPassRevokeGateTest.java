package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassScanLogRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md Đợt 0 / B1 + B2: thẻ đã thu hồi phải bị cổng từ chối, và huỷ đơn phải khoá được
 * cả thẻ ĐÃ quét (mỗi đơn chỉ có 1 thẻ nhiều buổi — học viên nghỉ giữa khoá gần như chắc chắn đã quét).
 */
@ExtendWith(MockitoExtension.class)
class MoovPassRevokeGateTest {

    @Mock MoovPassKeyRepository keyRepository;
    @Mock MoovPassScanLogRepository scanLogRepository;
    @Mock StaffRepository staffRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock ClassRepository classRepository;
    @Mock ClassScheduleRepository classScheduleRepository;
    @Mock AttendanceRepository attendanceRepository;
    @Mock NotificationService notificationService;
    @Mock DelegationGuard delegationGuard;
    @Mock CallerContextService callerContextService;
    @Mock StudentRepository studentRepository;
    @Mock ParentRepository parentRepository;
    @Mock QRCodeService qrCodeService;
    @Mock CenterKeyConfigRepository keyConfigRepository;
    @Mock RevenueLedgerService revenueLedgerService;
    @Mock PlanQuotaValidator quotaValidator;
    @Mock InvoiceRepository invoiceRepository;
    @Mock com.moovpark.moovparkbackend.services.BankAccountService bankAccountService;

    @InjectMocks MoovPassServiceImpl moovPassService;
    @InjectMocks MoovPassKeyServiceImpl keyService;

    private MoovPassKey sessionPass() {
        return MoovPassKey.builder()
                .id(1).partnerId(10).classId(20).studentId(30)
                .keyCode("KEY-1").passCategory(2).passType(3)
                .totalSessions(10).remainingSessions(9)
                .generatedAt(LocalDateTime.now().minusDays(3))
                .firstScanAt(LocalDateTime.now().minusDays(2))
                .build();
    }

    @Test
    void checkIn_revokedPass_isRejected_andNothingIsWritten() {
        Staff staff = Staff.builder().id(5).userId(1).partnerId(10).role(StaffRole.RECEPTION).isActive(true).build();
        when(staffRepository.findById(5)).thenReturn(Optional.of(staff));
        MoovPassKey pass = sessionPass();
        pass.revoke("Registration cancelled");
        when(keyRepository.findByKeyCode("KEY-1")).thenReturn(Optional.of(pass));

        var result = moovPassService.checkIn("KEY-1", 5, 20);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).containsIgnoringCase("cancelled");
        // Thẻ đã thu hồi: không trừ buổi, không ghi log quét, không điểm danh.
        assertThat(pass.getRemainingSessions()).isEqualTo(9);
        verify(scanLogRepository, never()).save(any());
        verify(attendanceRepository, never()).save(any());
    }

    @Test
    void revokeBundled_locksAlreadyScannedPass_andKeepsScanHistory() {
        MoovPassKey scanned = sessionPass();
        when(keyRepository.findByRegistrationRequestId(7)).thenReturn(List.of(scanned));

        int revoked = keyService.revokeBundledForRegistration(7, "student dropped out");

        assertThat(revoked).isEqualTo(1);
        assertThat(scanned.isRevoked()).isTrue();
        assertThat(scanned.getRevokedReason()).isEqualTo("student dropped out");
        // Lịch sử quét (firstScanAt) giữ nguyên — revoke chỉ chặn các lần quét SAU.
        assertThat(scanned.getFirstScanAt()).isNotNull();
        verify(keyRepository).saveAll(List.of(scanned));
    }

    @Test
    void revokeBundled_isIdempotent_forAlreadyRevokedPass() {
        MoovPassKey pass = sessionPass();
        pass.revoke("first");
        LocalDateTime firstRevokedAt = pass.getRevokedAt();
        when(keyRepository.findByRegistrationRequestId(7)).thenReturn(List.of(pass));

        int revoked = keyService.revokeBundledForRegistration(7, "second");

        assertThat(revoked).isZero();
        assertThat(pass.getRevokedReason()).isEqualTo("first");
        assertThat(pass.getRevokedAt()).isEqualTo(firstRevokedAt);
    }

    @Test
    void restore_onlyReopensPassesRevokedByWithdrawal() {
        MoovPassKey withdrawn = sessionPass();
        withdrawn.revoke(MoovPassKey.REVOKE_REASON_WITHDRAWN);
        MoovPassKey cancelled = sessionPass();
        cancelled.revoke("Registration cancelled");

        assertThat(withdrawn.restore()).isTrue();
        assertThat(withdrawn.isRevoked()).isFalse();
        // Thẻ bị khoá vì huỷ đơn là terminal — rút lớp nhầm mới được hoàn tác, huỷ đơn thì không.
        assertThat(cancelled.restore()).isFalse();
        assertThat(cancelled.isRevoked()).isTrue();
    }
}
