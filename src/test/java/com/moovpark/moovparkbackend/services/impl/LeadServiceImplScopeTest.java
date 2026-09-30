package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.AssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.RouteRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.UpdateStageRequest;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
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
import static org.junit.jupiter.api.Assertions.assertNull;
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

    // P4.3: luật "trụ sở chỉ xem lead của đơn vị đối tác" được kiểm ở P43PartnerRunReadOnlyIT.
    @Mock com.moovpark.moovparkbackend.services.OperatingUnitService operatingUnitService;

    @InjectMocks LeadServiceImpl leadService;

    @Test
    void branchSalesListsOnlyAssignedLeadsAndPoolFromOwnBranch() {
        User user = User.builder().id(99).build();
        when(callerContextService.resolve(user)).thenReturn(branchSales());
        when(leadRepository.findAllByRootScopeAndStaff(22, 7)).thenReturn(List.of());
        when(leadRepository.findUnassignedByAssignedPartnerId(22)).thenReturn(List.of());

        leadService.listLeads(user, null);

        verify(leadRepository).findAllByRootScopeAndStaff(22, 7);
        verify(leadRepository).findUnassignedByAssignedPartnerId(22);
    }

    @Test
    void branchSalesCanClaimRootSourceLeadAfterItIsRoutedToTheirBranch() {
        User user = User.builder().id(99).build();
        Lead unassigned = lead(101, 1, 22, null);
        Lead claimed = lead(101, 1, 22, 7);

        when(callerContextService.resolve(user)).thenReturn(branchSales());
        when(leadRepository.findById(101))
                .thenReturn(Optional.of(unassigned), Optional.of(claimed));
        when(leadRepository.claimIfUnassigned(101, 7, 22)).thenReturn(1);
        when(staffRepository.findById(7)).thenReturn(Optional.empty());
        when(partnerRepository.findById(1))
                .thenReturn(Optional.of(Partner.builder().id(1).name("Center root").build()));
        when(partnerRepository.findById(22))
                .thenReturn(Optional.of(Partner.builder().id(22).parentId(1).name("Branch").build()));

        var response = leadService.claim(user, 101);

        assertEquals(7, response.assignedStaffId());
        verify(leadRepository).claimIfUnassigned(101, 7, 22);
    }

    @Test
    void branchSalesCannotClaimLeadStillInRootPool() {
        User user = User.builder().id(99).build();
        when(callerContextService.resolve(user)).thenReturn(branchSales());
        when(leadRepository.findById(101)).thenReturn(Optional.of(lead(101, 1, 1, null)));

        assertThrows(ForbiddenException.class, () -> leadService.claim(user, 101));
    }

    @Test
    void branchSalesCanUpdateAssignedLeadWhoseSourceIsCenterRoot() {
        User user = User.builder().id(99).build();
        Lead assigned = lead(102, 1, 22, 7);

        when(callerContextService.resolve(user)).thenReturn(branchSales());
        when(leadRepository.findById(102)).thenReturn(Optional.of(assigned));
        when(staffRepository.findById(7)).thenReturn(Optional.empty());
        when(partnerRepository.findById(1))
                .thenReturn(Optional.of(Partner.builder().id(1).name("Center root").build()));
        when(partnerRepository.findById(22))
                .thenReturn(Optional.of(Partner.builder().id(22).parentId(1).name("Branch").build()));

        var response = leadService.updateStage(user, 102, new UpdateStageRequest("CONTACTED"));

        assertEquals("CONTACTED", response.stage());
        verify(leadRepository).save(assigned);
    }

    @Test
    void rootOwnerCanRouteLeadToBranchPoolAndClearAssignee() {
        User user = User.builder().id(1).build();
        CallerContext rootOwner = new CallerContext(
                1, 1, true, null, null, true, "Center root", "Center root");
        Lead lead = lead(103, 1, 1, 7);
        Partner root = Partner.builder().id(1).name("Center root").build();
        Partner branch = Partner.builder().id(22).parentId(1).name("Branch").build();

        when(callerContextService.resolve(user)).thenReturn(rootOwner);
        when(callerContextService.ownsNode(rootOwner, 22)).thenReturn(true);
        when(leadRepository.findById(103)).thenReturn(Optional.of(lead));
        when(partnerRepository.findById(1)).thenReturn(Optional.of(root));
        when(partnerRepository.findById(22)).thenReturn(Optional.of(branch));
        when(staffRepository.findActiveWithUserByPartnerId(22)).thenReturn(List.of());

        var response = leadService.route(user, 103, new RouteRequest(22));

        assertEquals(22, response.assignedPartnerId());
        assertNull(response.assignedStaffId());
        verify(leadRepository).save(lead);
    }

    @Test
    void assigningBranchSalesAlsoMovesOperationalOwnershipToThatBranch() {
        User user = User.builder().id(1).build();
        CallerContext rootOwner = new CallerContext(
                1, 1, true, null, null, true, "Center root", "Center root");
        Lead lead = lead(104, 1, 1, null);
        Partner root = Partner.builder().id(1).name("Center root").build();
        Partner branch = Partner.builder().id(22).parentId(1).name("Branch").build();
        Staff branchSales = Staff.builder().id(9).partnerId(22).role(StaffRole.SALES).build();

        when(callerContextService.resolve(user)).thenReturn(rootOwner);
        when(leadRepository.findById(104)).thenReturn(Optional.of(lead));
        when(staffRepository.findByIdAndRootScopeWithUser(9, 1)).thenReturn(Optional.of(branchSales));
        when(staffRepository.findById(9)).thenReturn(Optional.of(branchSales));
        when(partnerRepository.findById(1)).thenReturn(Optional.of(root));
        when(partnerRepository.findById(22)).thenReturn(Optional.of(branch));

        var response = leadService.assign(user, 104, new AssignRequest(9));

        assertEquals(22, response.assignedPartnerId());
        assertEquals(9, response.assignedStaffId());
        verify(leadRepository).save(lead);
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

    private Lead lead(Integer id, Integer sourcePartnerId, Integer assignedPartnerId, Integer assignedStaffId) {
        return Lead.builder()
                .id(id)
                .partnerId(sourcePartnerId)
                .sourcePartnerId(sourcePartnerId)
                .assignedPartnerId(assignedPartnerId)
                .assignedStaffId(assignedStaffId)
                .parentName("Parent")
                .source(LeadSource.WEB_FORM)
                .stage(LeadStage.NEW)
                .build();
    }
}
