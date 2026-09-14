package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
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
import com.moovpark.moovparkbackend.services.CallerContext;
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
import org.springframework.data.domain.PageRequest;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MoovPassAuthorizationScopeTest {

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

    @Test
    void scanHistoryRejectsPartnerOutsideCallerTenantTree() {
        User caller = User.builder().id(10).build();
        CallerContext context = new CallerContext(1, 1, true, null, null, true, "Root", "Root");
        when(callerContextService.resolve(caller)).thenReturn(context);
        when(callerContextService.ownsNode(context, 99)).thenReturn(false);

        assertThatThrownBy(() -> moovPassService.getScanHistory(
                caller, 99, null, null, null, null, PageRequest.of(0, 20)))
                .isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(scanLogRepository);
        verifyNoInteractions(delegationGuard);
    }

    @Test
    void printRejectsKeyOwnedByAnotherTenant() {
        MoovPassKey foreignKey = MoovPassKey.builder().id(77).partnerId(99).build();
        when(keyRepository.findById(77)).thenReturn(Optional.of(foreignKey));
        when(partnerRepository.findById(99))
                .thenReturn(Optional.of(Partner.builder().id(99).parentId(98).build()));

        assertThatThrownBy(() -> keyService.getPrintKey(77, 1))
                .isInstanceOf(ForbiddenException.class);

        verify(keyRepository).findById(77);
        verify(keyRepository, never()).findByIdIn(org.mockito.ArgumentMatchers.anyList());
    }
}
