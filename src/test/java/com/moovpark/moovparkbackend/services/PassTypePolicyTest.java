package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** §11.8: vé vào cổng / vé ngày chỉ cây COMPLEX; thẻ buổi học mọi cây. */
class PassTypePolicyTest {

    private final PartnerRepository partnerRepository = mock(PartnerRepository.class);
    private final PassTypePolicy policy = new PassTypePolicy(partnerRepository);

    private final Partner complex = Partner.builder().id(1).type(PartnerType.COMPLEX).build();
    private final Partner center = Partner.builder().id(2).type(PartnerType.CENTER).build();
    private final Partner zone = Partner.builder().id(3).type(PartnerType.PARTNER).parentId(1).build();
    private final Partner branch = Partner.builder().id(4).type(PartnerType.PARTNER).parentId(2).build();

    @Test
    void complexTreeSellsEveryPassType() {
        when(partnerRepository.findById(1)).thenReturn(Optional.of(complex));

        for (int passType = 1; passType <= 3; passType++) {
            assertThat(policy.allows(complex, passType)).isTrue();
            assertThat(policy.allows(zone, passType)).isTrue();
        }
    }

    @Test
    void centerTreeOnlySellsSessionPasses() {
        when(partnerRepository.findById(2)).thenReturn(Optional.of(center));

        assertThat(policy.allows(center, PassTypePolicy.SESSION)).isTrue();
        assertThat(policy.allows(branch, PassTypePolicy.SESSION)).isTrue();
        assertThat(policy.allows(center, PassTypePolicy.ENTRY)).isFalse();
        assertThat(policy.allows(branch, PassTypePolicy.DAY)).isFalse();
        assertThatThrownBy(() -> policy.assertAllowed(branch, PassTypePolicy.ENTRY))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("complexes");
    }
}
