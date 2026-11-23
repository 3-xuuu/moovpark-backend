package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.WithdrawRequest;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.EnrollmentService;
import com.moovpark.moovparkbackend.services.StudentAccessContext;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md Đợt 0 / B7: rút lớp từ màn học viên phải khoá thẻ như luồng huỷ đơn, và không được
 * "bỏ rút" một lớp mà đơn đã bị huỷ. Việc đổi trạng thái ghi danh nằm ở {@link EnrollmentService} (kiểm riêng).
 */
@ExtendWith(MockitoExtension.class)
class StudentServiceImplWithdrawTest {

    @Mock StudentRepository studentRepository;
    @Mock ParentRepository parentRepository;
    @Mock ClassRepository classRepository;
    @Mock StudentClassRepository studentClassRepository;
    @Mock RegistrationRequestRepository registrationRepository;
    @Mock MoovPassKeyRepository moovPassKeyRepository;
    @Mock EnrollmentService enrollmentService;
    @Mock UserRepository userRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock ObjectMapper objectMapper;
    @Mock PlanQuotaValidator quotaValidator;
    @Mock DelegationGuard delegationGuard;
    @Mock com.moovpark.moovparkbackend.utils.PhoneBlindIndex phoneBlindIndex;
    @Mock com.moovpark.moovparkbackend.services.OperatingUnitService operatingUnitService;
    @Mock com.moovpark.moovparkbackend.services.ParentProvisioningService parentProvisioningService;

    @InjectMocks StudentServiceImpl studentService;

    private static final StudentAccessContext CTX = new StudentAccessContext(10, false);

    private StudentClass studentClass(int classId, boolean withdrawn) {
        return StudentClass.builder().studentId(5).classId(classId)
                .registrationDate(LocalDateTime.now())
                .status(withdrawn ? EnrollmentStatus.WITHDRAWN : EnrollmentStatus.ACTIVE).build();
    }

    private RegistrationRequest registration(int id, int classId, RegistrationStatus status) {
        return RegistrationRequest.builder().id(id).studentId(5).classId(classId).partnerId(10).status(status).build();
    }

    private MoovPassKey pass() {
        return MoovPassKey.builder().id(1).partnerId(10).keyCode("K").passCategory(2).passType(3)
                .totalSessions(10).remainingSessions(8)
                .generatedAt(LocalDateTime.now().minusDays(5))
                .firstScanAt(LocalDateTime.now().minusDays(1)).build();
    }

    private void givenRootCaller() {
        when(partnerRepository.findById(10)).thenReturn(Optional.of(Partner.builder().id(10).build()));
    }

    @Test
    void withdrawing_revokesThePass_evenAfterItWasScanned_andWithdrawsTheEnrollment() {
        StudentClass sc = studentClass(20, false);
        MoovPassKey pass = pass();
        givenRootCaller();
        when(studentClassRepository.findByStudentIdAndPartnerId(5, 10)).thenReturn(List.of(sc));
        when(registrationRepository.findByStudentId(5))
                .thenReturn(List.of(registration(7, 20, RegistrationStatus.CONFIRMED)));
        when(moovPassKeyRepository.findByRegistrationRequestId(7)).thenReturn(List.of(pass));

        studentService.withdrawClasses(new WithdrawRequest(5, List.of(20)), CTX);

        assertThat(pass.isRevoked()).isTrue();
        assertThat(pass.getRevokedReason()).isEqualTo(MoovPassKey.REVOKE_REASON_WITHDRAWN);
        verify(enrollmentService).withdraw(5, 20, "Withdrawn from the student screen", null);
        verify(enrollmentService, never()).restore(anyInt(), anyInt(), any());
    }

    @Test
    void undoingAMistakenWithdrawal_restoresThePassAndTheEnrollment() {
        StudentClass sc = studentClass(20, true);
        StudentClass other = studentClass(30, false);
        MoovPassKey pass = pass();
        pass.revoke(MoovPassKey.REVOKE_REASON_WITHDRAWN);
        givenRootCaller();
        when(studentClassRepository.findByStudentIdAndPartnerId(5, 10)).thenReturn(List.of(sc, other));
        when(registrationRepository.findByStudentId(5))
                .thenReturn(List.of(registration(7, 20, RegistrationStatus.CONFIRMED)));
        when(moovPassKeyRepository.findByRegistrationRequestId(7)).thenReturn(List.of(pass));

        // Rút lớp 30, không rút lớp 20 nữa → lớp 20 được phục hồi.
        studentService.withdrawClasses(new WithdrawRequest(5, List.of(30)), CTX);

        assertThat(pass.isRevoked()).isFalse();
        verify(enrollmentService).restore(5, 20, null);
        verify(enrollmentService).withdraw(5, 30, "Withdrawn from the student screen", null);
    }

    @Test
    void classWhoseRegistrationWasCancelled_staysWithdrawn() {
        StudentClass cancelledClass = studentClass(20, true);
        StudentClass otherClass = studentClass(21, false);
        MoovPassKey cancelledPass = pass();
        cancelledPass.revoke("Registration cancelled");
        givenRootCaller();
        when(studentClassRepository.findByStudentIdAndPartnerId(5, 10))
                .thenReturn(List.of(cancelledClass, otherClass));
        when(registrationRepository.findByStudentId(5)).thenReturn(List.of(
                registration(7, 20, RegistrationStatus.CANCELLED),
                registration(8, 21, RegistrationStatus.CONFIRMED)));
        when(moovPassKeyRepository.findByRegistrationRequestId(8)).thenReturn(List.of(pass()));

        // Client gửi danh sách "đang rút" chỉ có lớp 21: lớp 20 (đơn đã huỷ) không được tự sống lại.
        studentService.withdrawClasses(new WithdrawRequest(5, List.of(21)), CTX);

        assertThat(cancelledPass.isRevoked()).isTrue();
        verify(enrollmentService, never()).restore(anyInt(), anyInt(), any());
        verify(enrollmentService).withdraw(5, 21, "Withdrawn from the student screen", null);
    }

    @Test
    void classBeingCancelled_staysWithdrawn_insteadOfFailingTheWholeRequest() {
        StudentClass cancellingClass = studentClass(20, true);
        StudentClass otherClass = studentClass(21, false);
        givenRootCaller();
        when(studentClassRepository.findByStudentIdAndPartnerId(5, 10))
                .thenReturn(List.of(cancellingClass, otherClass));
        when(registrationRepository.findByStudentId(5)).thenReturn(List.of(
                registration(8, 21, RegistrationStatus.CONFIRMED)));
        when(moovPassKeyRepository.findByRegistrationRequestId(8)).thenReturn(List.of(pass()));
        com.moovpark.moovparkbackend.models.ClassEntity cancelling = new com.moovpark.moovparkbackend.models.ClassEntity();
        cancelling.setCancellationStartedAt(java.time.LocalDateTime.now());
        when(classRepository.findById(20)).thenReturn(java.util.Optional.of(cancelling));

        // Lớp 20 đang huỷ: DB không cho kích hoạt lại ghi danh -> bỏ qua, vẫn rút lớp 21.
        studentService.withdrawClasses(new WithdrawRequest(5, List.of(21)), CTX);

        verify(enrollmentService, never()).restore(anyInt(), anyInt(), any());
        verify(enrollmentService).withdraw(5, 21, "Withdrawn from the student screen", null);
    }
}
