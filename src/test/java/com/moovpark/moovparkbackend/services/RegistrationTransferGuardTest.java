package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RegistrationTransferGuardTest {
    @Mock EnrollmentChangeService changeService;
    @Mock RegistrationRequestRepository registrationRepository;
    @Mock SessionLedgerService sessionLedgerService;
    @InjectMocks EnrollmentExitService service;

    private StudentClass enrollment() {
        var registration=RegistrationRequest.builder().id(100).studentId(5).classId(10).status(RegistrationStatus.CONFIRMED).build();
        when(registrationRepository.findById(100)).thenReturn(Optional.of(registration));
        var enrollment=StudentClass.builder().studentId(5).classId(10).registrationRequestId(100).build();
        when(changeService.enrollment(5,10)).thenReturn(enrollment);
        return enrollment;
    }
    @Test void transferredOutRegistrationCannotReverseTheMoneyAlreadyMoved() {
        var e=enrollment();e.setStatus(EnrollmentStatus.WITHDRAWN);
        assertThatThrownBy(() -> service.assertFullReversalAllowed(100)).isInstanceOf(BusinessException.class).hasMessageContaining("no longer owns");
        verifyNoInteractions(sessionLedgerService);
    }
    @Test void returningToOldClassDoesNotRestoreTheOldRegistrationsRefundRight() {
        var e=enrollment();e.setEnrollmentTransferId(90);e.setRegistrationRequestId(null);
        assertThatThrownBy(() -> service.assertFullReversalAllowed(100)).isInstanceOf(BusinessException.class).hasMessageContaining("no longer owns");
    }
    @Test void currentUnstartedRegistrationStillAllowsTheOriginalCancellationFlow() {
        enrollment();
        assertThatCode(() -> service.assertFullReversalAllowed(100)).doesNotThrowAnyException();
    }
}
