package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.StudentAccessContext;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentServiceImplAccessTest {

    @Mock StudentRepository studentRepository;
    @Mock ParentRepository parentRepository;
    @Mock ClassRepository classRepository;
    @Mock StudentClassRepository studentClassRepository;
    @Mock UserRepository userRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock ObjectMapper objectMapper;
    @Mock PlanQuotaValidator quotaValidator;
    @Mock DelegationGuard delegationGuard;
    @Mock com.moovpark.moovparkbackend.utils.PhoneBlindIndex phoneBlindIndex;
    // P4.3: luật "root chỉ xem học viên của đơn vị đối tác" được kiểm ở P43PartnerRunReadOnlyIT.
    @Mock com.moovpark.moovparkbackend.services.OperatingUnitService operatingUnitService;

    @InjectMocks StudentServiceImpl studentService;

    @Test
    void salesStaffAtBranchCanPageStudentsWithoutOwnerDelegation() {
        var pageable = PageRequest.of(0, 25);
        when(partnerRepository.findById(22)).thenReturn(Optional.of(branch()));
        when(phoneBlindIndex.searchTerms("")).thenReturn(com.moovpark.moovparkbackend.utils.PhoneBlindIndex.SearchTerms.NONE);
        when(studentRepository.pageStudentIdsInZoneScope(22, "", "", "", pageable))
                .thenReturn(Page.empty(pageable));

        studentService.pageStudents(new StudentAccessContext(22, false), "", null, pageable);

        verifyNoInteractions(delegationGuard);
    }

    @Test
    void branchOwnerStillRequiresManageStudentsDelegation() {
        var pageable = PageRequest.of(0, 25);
        when(partnerRepository.findById(22)).thenReturn(Optional.of(branch()));
        when(phoneBlindIndex.searchTerms("")).thenReturn(com.moovpark.moovparkbackend.utils.PhoneBlindIndex.SearchTerms.NONE);
        when(studentRepository.pageStudentIdsInZoneScope(eq(22), eq(""), eq(""), eq(""), any()))
                .thenReturn(Page.empty(pageable));

        studentService.pageStudents(new StudentAccessContext(22, true), "", null, pageable);

        verify(delegationGuard).assertDelegated(22, DelegatedCapability.MANAGE_STUDENTS);
    }

    private Partner branch() {
        return Partner.builder().id(22).parentId(1).name("Branch 22").build();
    }
}
