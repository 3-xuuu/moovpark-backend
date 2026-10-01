package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.request.MoovPassTopUpDecisionRequests.RejectRequest;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.PassTypePolicy;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * P4.6 (docs/ROLE_FUNCTION_MAP.md §11.8): trụ sở CENTER không phát hành thẻ; loại vé đi qua
 * {@link PassTypePolicy}; root thấy được hàng chờ nạp buổi của chi nhánh/khu con mà nó duyệt được.
 * P4.11: trừ đơn vị đối tác đã có màn MoovPass — họ tự duyệt.
 */
@ExtendWith(MockitoExtension.class)
class MoovPassIssuePolicyTest {

    @Mock PartnerRepository partnerRepository;
    @Mock DelegationGuard delegationGuard;
    @Mock PlanQuotaValidator quotaValidator;
    @Mock PassTypePolicy passTypePolicy;
    @Mock MoovPassKeyRepository keyRepository;
    @Mock MoovPassTopUpRequestRepository requestRepository;

    @InjectMocks MoovPassKeyServiceImpl keyService;
    @InjectMocks MoovPassTopUpServiceImpl topUpService;

    private static GenerateMoovPassRequest entryPasses() {
        return new GenerateMoovPassRequest(null, null, 1, PassTypePolicy.ENTRY, 1, "Be Na", null);
    }

    @Test
    void centerHeadquartersCannotIssuePasses() {
        when(partnerRepository.findById(2)).thenReturn(Optional.of(
                Partner.builder().id(2).type(PartnerType.CENTER).build()));

        assertThatThrownBy(() -> keyService.generateKeys(entryPasses(), 2))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("branch");
        verify(keyRepository, never()).save(any());
    }

    @Test
    void branchIssuingAPassTypeItsTreeDoesNotSellIsRejected() {
        Partner branch = Partner.builder().id(4).type(PartnerType.PARTNER).parentId(2).build();
        when(partnerRepository.findById(4)).thenReturn(Optional.of(branch));
        doThrow(new BusinessException("Entry and day passes are only available at complexes."))
                .when(passTypePolicy).assertAllowed(branch, PassTypePolicy.ENTRY);

        assertThatThrownBy(() -> keyService.generateKeys(entryPasses(), 4))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("complexes");
        verify(keyRepository, never()).save(any());
    }

    @Test
    void rootPendingTopUpsIncludeChildNodes() {
        when(partnerRepository.findByParentId(1)).thenReturn(List.of(
                Partner.builder().id(3).type(PartnerType.PARTNER).parentId(1).build()));
        MoovPassTopUpRequest zoneRequest = MoovPassTopUpRequest.builder()
                .id(9).partnerId(3).moovPassKeyId(70).status(MoovPassTopUpRequestStatus.PENDING).build();
        when(requestRepository.findByPartnerIdInAndStatusOrderByRequestedAtAsc(
                List.of(1, 3), MoovPassTopUpRequestStatus.PENDING)).thenReturn(List.of(zoneRequest));

        assertThat(topUpService.listPendingForPartner(1)).hasSize(1);
    }

    @Test
    void rootPendingTopUpsSkipPartnerRunUnitsThatReviewThemselves() {
        Partner leasedWithMoovPass = Partner.builder().id(5).type(PartnerType.PARTNER).parentId(1)
                .operatedBy(OperatedBy.THIRD_PARTY).build();
        Partner leasedWithoutMoovPass = Partner.builder().id(6).type(PartnerType.PARTNER).parentId(1)
                .operatedBy(OperatedBy.THIRD_PARTY).build();
        when(partnerRepository.findByParentId(1)).thenReturn(List.of(
                Partner.builder().id(3).type(PartnerType.PARTNER).parentId(1).build(),
                leasedWithMoovPass, leasedWithoutMoovPass));
        when(delegationGuard.isDelegated(leasedWithMoovPass, DelegatedCapability.MANAGE_MOOVPASS)).thenReturn(true);
        when(requestRepository.findByPartnerIdInAndStatusOrderByRequestedAtAsc(
                List.of(1, 3, 6), MoovPassTopUpRequestStatus.PENDING)).thenReturn(List.of());

        assertThat(topUpService.listPendingForPartner(1)).isEmpty();
    }

    @Test
    void rootCannotDecideTopUpOfPartnerRunUnit() {
        when(requestRepository.findById(9)).thenReturn(Optional.of(MoovPassTopUpRequest.builder()
                .id(9).partnerId(5).moovPassKeyId(70).status(MoovPassTopUpRequestStatus.PENDING).build()));
        Partner leased = Partner.builder().id(5).name("Khu Lego").type(PartnerType.PARTNER).parentId(1)
                .operatedBy(OperatedBy.THIRD_PARTY).build();
        when(partnerRepository.findById(5)).thenReturn(Optional.of(leased));
        when(delegationGuard.isDelegated(leased, DelegatedCapability.MANAGE_MOOVPASS)).thenReturn(true);

        assertThatThrownBy(() -> topUpService.reject(9, 1, new RejectRequest("no")))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("partner company");
        verify(requestRepository, never()).save(any());
    }
}
