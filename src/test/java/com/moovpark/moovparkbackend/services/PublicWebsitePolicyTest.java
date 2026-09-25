package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * PublicWebsitePolicy — luật DUY NHẤT cho "cây tenant có website công khai không".
 *
 * <p>Pin lỗi L13 (docs/ROLE_FUNCTION_MAP.md): CENTER gói Professional mua add-on
 * Website trước đây vẫn bị trang public trả 404 vì luật chỉ xét loại tenant.</p>
 *
 * <p>Cây trong test: CENTER (id 1) → chi nhánh (id 2); COMPLEX (id 5).</p>
 */
@ExtendWith(MockitoExtension.class)
class PublicWebsitePolicyTest {

    private static final int CENTER_ID = 1;
    private static final int BRANCH_ID = 2;
    private static final int COMPLEX_ID = 5;

    @Mock PartnerRepository partnerRepository;
    @Mock FlexibleAddonService flexibleAddonService;
    @InjectMocks PublicWebsitePolicy policy;

    private Partner center;
    private Partner branch;
    private Partner complex;

    @BeforeEach
    void tree() {
        center = Partner.builder().name("Center").type(PartnerType.CENTER).build();
        center.setId(CENTER_ID);
        branch = Partner.builder().name("Branch").type(PartnerType.PARTNER).parentId(CENTER_ID).build();
        branch.setId(BRANCH_ID);
        complex = Partner.builder().name("Complex").type(PartnerType.COMPLEX).build();
        complex.setId(COMPLEX_ID);
    }

    @Test
    @DisplayName("COMPLEX luôn có website — không cần hỏi entitlement")
    void complexAlwaysActive() {
        assertThat(policy.isActive(complex)).isTrue();
        verify(flexibleAddonService, never()).hasEntitlement(anyInt(), any());
    }

    @Test
    @DisplayName("L13: CENTER có add-on Website còn hiệu lực → website hoạt động")
    void centerWithAddonIsActive() {
        when(flexibleAddonService.hasEntitlement(CENTER_ID, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN))
                .thenReturn(true);

        assertThat(policy.isActive(center)).isTrue();
    }

    @Test
    @DisplayName("CENTER chưa mua / add-on hết hạn → website không hoạt động")
    void centerWithoutAddonIsInactive() {
        when(flexibleAddonService.hasEntitlement(CENTER_ID, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN))
                .thenReturn(false);

        assertThat(policy.isActive(center)).isFalse();
    }

    @Test
    @DisplayName("Chi nhánh truyền vào isActive → false (phải đi qua isActiveForNode)")
    void branchIsNotARoot() {
        assertThat(policy.isActive(branch)).isFalse();
        assertThat(policy.isActive(null)).isFalse();
    }

    @Test
    @DisplayName("Chi nhánh thừa hưởng website của root")
    void branchInheritsRoot() {
        when(partnerRepository.findById(BRANCH_ID)).thenReturn(Optional.of(branch));
        when(partnerRepository.findById(CENTER_ID)).thenReturn(Optional.of(center));
        when(flexibleAddonService.hasEntitlement(CENTER_ID, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN))
                .thenReturn(true);

        assertThat(policy.isActiveForNode(BRANCH_ID)).isTrue();
    }

    @Test
    @DisplayName("Node là root → dùng chính nó, không leo thêm")
    void rootNodeResolvesToItself() {
        when(partnerRepository.findById(COMPLEX_ID)).thenReturn(Optional.of(complex));

        assertThat(policy.isActiveForNode(COMPLEX_ID)).isTrue();
    }

    @Test
    @DisplayName("Node không tồn tại / null → false, không ném lỗi (dùng khi build JWT)")
    void missingNodeIsInactive() {
        when(partnerRepository.findById(99)).thenReturn(Optional.empty());

        assertThat(policy.isActiveForNode(99)).isFalse();
        assertThat(policy.isActiveForNode(null)).isFalse();
    }
}
