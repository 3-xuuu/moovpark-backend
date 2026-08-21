package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.UpdateStageRequest;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeadSource;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.LeadActivityRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.LeadStageEventRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.LeadParentProfileService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.StudentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeadServiceImplScopeTest {

    @Mock LeadRepository leadRepository;
    @Mock LeadStageEventRepository stageEventRepository;
    @Mock LeadActivityRepository activityRepository;
    @Mock StaffRepository staffRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock ParentRepository parentRepository;
    @Mock CallerContextService callerContextService;
    @Mock StudentService studentService;
    @Mock LeadParentProfileService parentProfileService;
    @Mock NotificationService notificationService;
    @Mock RegistrationService registrationService;
    @Mock StudentRepository studentRepository;
    @Mock RegistrationRequestRepository registrationRequestRepository;
    @Mock UserRepository userRepository;

    @InjectMocks LeadServiceImpl leadService;

    @Test
    void branchSalesListsAssignedLeadsAndUnassignedPoolFromCenterRoot() {
        User user = User.builder().id(99).build();
        when(callerContextService.resolve(user)).thenReturn(branchSales());
        when(leadRepository.findAllByRootScopeAndStaff(1, 7)).thenReturn(List.of());
        when(leadRepository.findUnassignedByRootScope(1)).thenReturn(List.of());

        leadService.listLeads(user, null);

        verify(leadRepository).findAllByRootScopeAndStaff(1, 7);
        verify(leadRepository).findUnassignedByRootScope(1);
    }

    @Test
    void branchSalesCanClaimUnassignedLeadOwnedByCenterRoot() {
        User user = User.builder().id(99).build();
        Lead unassigned = lead(101, null);
        Lead claimed = lead(101, 7);

        when(callerContextService.resolve(user)).thenReturn(branchSales());
        when(leadRepository.findById(101))
                .thenReturn(Optional.of(unassigned), Optional.of(claimed));
        when(leadRepository.claimIfUnassigned(101, 7)).thenReturn(1);
        when(staffRepository.findById(7)).thenReturn(Optional.empty());
        when(partnerRepository.findById(1))
                .thenReturn(Optional.of(Partner.builder().id(1).name("Center root").build()));

        var response = leadService.claim(user, 101);

        assertEquals(7, response.assignedStaffId());
        verify(leadRepository).claimIfUnassigned(101, 7);
    }

    @Test
    void branchSalesCanUpdateAnAssignedLeadOwnedByCenterRoot() {
        User user = User.builder().id(99).build();
        Lead assigned = lead(102, 7);

        when(callerContextService.resolve(user)).thenReturn(branchSales());
        when(leadRepository.findById(102)).thenReturn(Optional.of(assigned));
        when(staffRepository.findById(7)).thenReturn(Optional.empty());
        when(partnerRepository.findById(1))
                .thenReturn(Optional.of(Partner.builder().id(1).name("Center root").build()));

        var response = leadService.updateStage(user, 102, new UpdateStageRequest("CONTACTED"));

        assertEquals("CONTACTED", response.stage());
        verify(leadRepository).save(assigned);
    }

    @Test
    void nonSalesStaffCannotClaimFromRootPool() {
        User user = User.builder().id(99).build();
        CallerContext reception = new CallerContext(
                22, 1, false, 8, StaffRole.RECEPTION, false, "Branch", "Center root");
        when(callerContextService.resolve(user)).thenReturn(reception);

        assertThrows(ForbiddenException.class, () -> leadService.claim(user, 101));

        verifyNoInteractions(leadRepository);
    }

    private CallerContext branchSales() {
        return new CallerContext(22, 1, false, 7, StaffRole.SALES, false, "Branch", "Center root");
    }

    private Lead lead(Integer id, Integer assignedStaffId) {
        return Lead.builder()
                .id(id)
                .partnerId(1)
                .assignedStaffId(assignedStaffId)
                .parentName("Parent")
                .source(LeadSource.WEB_FORM)
                .stage(LeadStage.NEW)
                .build();
    }
}
