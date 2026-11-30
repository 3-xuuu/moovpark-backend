package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.AddPartnerRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * P4.8 (docs/ROLE_FUNCTION_MAP.md §11): root vẫn là bên uỷ quyền, nhưng chi nhánh của CENTER
 * được tạo với bộ công tắc bật sẵn để tự vận hành ngay; khu của COMPLEX là khu tự vận hành nên
 * không có quyền nào.
 */
@ExtendWith(MockitoExtension.class)
class PartnerBranchDefaultsTest {

    @Mock PartnerRepository partnerRepository;
    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock EmailService emailService;
    @Mock com.moovpark.moovparkbackend.services.AuthService authService;
    @Mock PasswordGeneratorService passwordGenerator;

    @InjectMocks PartnerServiceImpl partnerService;

    private final AddPartnerRequest request = new AddPartnerRequest("hn@branch.test", "Chi nhánh Hà Nội", "0900000000", null, null);

    @Test
    void centerBranchStartsWithDefaultCapabilitiesButNotMoneyOrBrand() {
        Partner saved = createChildOf(Partner.builder().id(1).type(PartnerType.CENTER).partnerQuota(5).planName("Professional").build());

        assertThat(saved.getDelegatedCapabilities())
                .containsExactlyInAnyOrderElementsOf(DelegatedCapability.newBranchDefaults())
                .contains(DelegatedCapability.MANAGE_TEACHERS, DelegatedCapability.MANAGE_RECRUITMENT,
                        DelegatedCapability.MANAGE_STAFF)
                .doesNotContain(DelegatedCapability.MANAGE_BANK_ACCOUNTS,
                        DelegatedCapability.MANAGE_PAYMENT_PROVIDER,
                        DelegatedCapability.MANAGE_CERTIFICATE_TEMPLATES);
    }

    @Test
    void complexZoneStartsWithNoCapabilities() {
        Partner saved = createChildOf(Partner.builder().id(2).type(PartnerType.COMPLEX).build());

        assertThat(saved.getDelegatedCapabilities()).isEmpty();
        assertThat(saved.getOperatedBy()).isEqualTo(OperatedBy.ROOT);
    }

    /** P4.2 (§11.12): khu cho thuê tự quản người + lương ngay từ lúc tạo, tiền thì chưa (P4.3). */
    @Test
    void leasedZoneStartsWithPeopleAndPayrollLockedOn() {
        AddPartnerRequest leased = new AddPartnerRequest("kid@zone.test", "Khu Kids", "0900000001", null,
                OperatedBy.THIRD_PARTY);
        Partner saved = createChildOf(Partner.builder().id(3).type(PartnerType.COMPLEX).build(), leased);

        assertThat(saved.getOperatedBy()).isEqualTo(OperatedBy.THIRD_PARTY);
        assertThat(saved.getDelegatedCapabilities())
                .containsExactlyInAnyOrderElementsOf(DelegatedCapability.thirdPartyLocked())
                .doesNotContain(DelegatedCapability.MANAGE_BANK_ACCOUNTS, DelegatedCapability.MANAGE_PAYMENT_PROVIDER);
    }

    /** P4.3 (§11.3 luật 3): chi nhánh nhượng quyền mặc định tự thu — STK + cổng bật sẵn, không khoá. */
    @Test
    void franchiseBranchStartsSelfCollecting() {
        AddPartnerRequest franchise = new AddPartnerRequest("q7@franchise.test", "Nhượng quyền Q7", "0900000002", null,
                OperatedBy.THIRD_PARTY);
        Partner saved = createChildOf(
                Partner.builder().id(4).type(PartnerType.CENTER).partnerQuota(5).planName("Professional").build(), franchise);

        assertThat(saved.getDelegatedCapabilities())
                .containsAll(DelegatedCapability.thirdPartyLocked())
                .containsAll(DelegatedCapability.franchiseMoneyDefaults());
    }

    private Partner createChildOf(Partner parent) {
        return createChildOf(parent, request);
    }

    private Partner createChildOf(Partner parent, AddPartnerRequest request) {
        when(partnerRepository.findById(parent.getId())).thenReturn(Optional.of(parent));
        if (parent.isCenter()) {
            when(partnerRepository.countByParentId(parent.getId())).thenReturn(0L);
        }

        partnerService.addSubPartner(request, parent.getId());

        ArgumentCaptor<Partner> captor = ArgumentCaptor.forClass(Partner.class);
        verify(partnerRepository).save(captor.capture());
        return captor.getValue();
    }
}
