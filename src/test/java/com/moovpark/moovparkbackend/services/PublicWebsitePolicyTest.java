package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
        // GOTCHA: planName BẮT BUỘC phải đặt. PlanType.fromDisplayName(null) trả về TRIAL,
        // và gói Trial thì không có trang public — partner dựng thiếu plan sẽ "tạm ngưng"
        // vì lý do chẳng liên quan gì tới add-on đang được test.
        center = Partner.builder().name("Center").type(PartnerType.CENTER)
                .planName(PlanType.PROFESSIONAL.getDisplayName()).build();
        center.setId(CENTER_ID);
        branch = Partner.builder().name("Branch").type(PartnerType.PARTNER).parentId(CENTER_ID).build();
        branch.setId(BRANCH_ID);
        complex = Partner.builder().name("Complex").type(PartnerType.COMPLEX)
                .planName(PlanType.HYPER_LICENSE.getDisplayName()).build();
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

    // ───────── Trang public còn mở hay đã tạm ngưng (§9.1 — chặn ở API, không chỉ ở FE) ─────────

    @Test
    @DisplayName("Add-on hết hạn: mọi endpoint public theo slug bị từ chối, không chỉ ẩn trang")
    void suspendedSite_isRefusedBySlug() {
        center.setSlug("abc");
        when(partnerRepository.findBySlug("abc")).thenReturn(Optional.of(center));
        when(flexibleAddonService.hasEntitlement(CENTER_ID, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN))
                .thenReturn(false);

        assertThatThrownBy(() -> policy.requireOpenPublicSite("abc"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("not available");
    }

    @Test
    @DisplayName("Add-on còn hiệu lực: resolve được partner để bán vé / nhận form")
    void openSite_resolvesThePartner() {
        center.setSlug("abc");
        when(partnerRepository.findBySlug("abc")).thenReturn(Optional.of(center));
        when(flexibleAddonService.hasEntitlement(CENTER_ID, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN))
                .thenReturn(true);

        assertThat(policy.requireOpenPublicSite("abc").getId()).isEqualTo(CENTER_ID);
    }

    @Test
    @DisplayName("Gói Trial không có trang public, dù loại node đúng")
    void trialPlan_hasNoPublicSite() {
        complex.setIsTrial(true);

        assertThat(policy.isPublicSiteOpen(complex)).isFalse();
    }

    @Test
    @DisplayName("Slug không tồn tại → 'not found', khác thông điệp với tạm ngưng")
    void unknownSlug_isNotFound() {
        when(partnerRepository.findBySlug("nope")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> policy.requireOpenPublicSite("nope"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("not found");
    }

    @Test
    @DisplayName("Flow bắt đầu bằng ID (đăng ký sự kiện của chi nhánh) xét theo website của ROOT")
    void nodeFlow_followsTheRootSite() {
        when(partnerRepository.findById(BRANCH_ID)).thenReturn(Optional.of(branch));
        when(partnerRepository.findById(CENTER_ID)).thenReturn(Optional.of(center));
        when(flexibleAddonService.hasEntitlement(CENTER_ID, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN))
                .thenReturn(false);

        assertThatThrownBy(() -> policy.requireOpenPublicSiteForNode(BRANCH_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Chi nhánh của COMPLEX: sự kiện vẫn nhận đăng ký (website lõi của tổ hợp)")
    void complexBranchFlow_staysOpen() {
        Partner zone = Partner.builder().name("Zone").type(PartnerType.PARTNER).parentId(COMPLEX_ID).build();
        zone.setId(7);
        when(partnerRepository.findById(7)).thenReturn(Optional.of(zone));
        when(partnerRepository.findById(COMPLEX_ID)).thenReturn(Optional.of(complex));

        policy.requireOpenPublicSiteForNode(7);   // không ném
    }
}
