package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RenewalCarryServiceTest {

    @Test
    void carryHonorsSourceContractWhenCurrentPolicyChanges() throws Exception {
        assertCarry("{\"completion\":{\"leftoverRule\":\"CARRY_TO_NEXT\"}}", "KEEP", 3);
        assertCarry("{\"completion\":{\"leftoverRule\":\"KEEP\"}}", "CARRY_TO_NEXT", 0);
        assertCarry("{\"completion\":{\"leftoverRule\":\"FORFEIT\"}}", "CARRY_TO_NEXT", 0);
    }

    @Test
    void missingSnapshotUsesCurrentPolicyButMissingSnapshotKeyUsesKeep() throws Exception {
        assertCarry(null, "CARRY_TO_NEXT", 3);
        assertCarry(null, "KEEP", 0);
        assertCarry("{}", "CARRY_TO_NEXT", 0);
    }

    private void assertCarry(String snapshot, String currentRule, int expected) throws Exception {
        var json = new ObjectMapper();
        var enrollments = mock(StudentClassRepository.class);
        var registrations = mock(RegistrationRequestRepository.class);
        var policies = mock(AcademicPolicyService.class);
        var offers = mock(RenewalOfferRepository.class);
        var classes = mock(ClassRepository.class);
        var partners = mock(PartnerRepository.class);
        var keys = mock(MoovPassKeyRepository.class);
        var ledger = mock(SessionLedgerService.class);
        var terms = new EnrollmentTerms(enrollments, registrations, policies);
        var service = new RenewalCarryService(offers, classes, partners, keys, terms, ledger);

        var sourceClass = new ClassEntity();
        sourceClass.setId(10);
        sourceClass.setPartnerId(1);
        var root = new Partner();
        root.setId(1);
        root.setType(com.moovpark.moovparkbackend.models.enums.PartnerType.CENTER);
        when(partners.findById(1)).thenReturn(Optional.of(root));
        when(classes.findById(10)).thenReturn(Optional.of(sourceClass));
        when(enrollments.findByStudentIdAndClassId(5, 10)).thenReturn(Optional.of(
                StudentClass.builder().studentId(5).classId(10).registrationRequestId(20).build()));
        when(registrations.findById(20)).thenReturn(Optional.of(RegistrationRequest.builder()
                .id(20).policySnapshot(snapshot == null ? null : json.readTree(snapshot)).build()));
        // Legacy enrollment has no signed snapshot, so only that case consults current policy.
        if (snapshot == null) {
            var resolved = new com.moovpark.moovparkbackend.dto.response.AcademicPolicyResponses.ResolvedPolicy(
                    json.readTree("{\"completion\":{\"leftoverRule\":\"" + currentRule + "\"}}"), List.of());
            when(policies.resolve(1, null, null)).thenReturn(resolved);
        }
        var renewal = RegistrationRequest.builder().id(30).build();
        when(offers.findFirstByRegistrationRequestId(30)).thenReturn(Optional.of(RenewalOffer.builder()
                .id(40).studentId(5).fromClassId(10).toClassId(11).status(RenewalOfferStatus.ACCEPTED).build()));
        var oldKey = MoovPassKey.builder().id(50).remainingSessions(3).build();
        var newKey = MoovPassKey.builder().id(51).remainingSessions(10).build();
        if (expected > 0) when(keys.findLiveSessionKeysForUpdate(5, 10)).thenReturn(List.of(oldKey));

        assertThat(service.carryInto(newKey, renewal)).isEqualTo(expected);
        if (expected > 0) verify(ledger).carryOver(eq(oldKey), eq(newKey), eq(3), anyString(), eq(40));
        else verifyNoInteractions(ledger, keys);
        if (snapshot != null) verifyNoInteractions(policies);
    }
}
