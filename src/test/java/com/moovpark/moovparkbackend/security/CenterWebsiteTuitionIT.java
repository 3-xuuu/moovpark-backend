package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.TuitionPlanRequests.SaveTuitionPlanRequest;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicTuitionPlan;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.TuitionPlanService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Chốt 2026-10-01 (V17): mục "Học phí" của website trung tâm lấy từ Bảng giá học phí, chỉ gói bật
 * "Hiện trên website". Sửa giá giữ nguyên cờ; lễ tân / kinh doanh không bật được.
 */
class CenterWebsiteTuitionIT extends RoleAuditTestSupport {

    @Autowired TenantService tenantService;
    @Autowired TuitionPlanService tuitionPlanService;

    private Partner websiteCenter(String name) {
        Partner center = rootCenter(name);
        center.setSlug(name.toLowerCase() + "-" + uid().toLowerCase());
        center.setPlanName("Hyper License"); // website có sẵn trong gói
        return partnerRepository.save(center);
    }

    private Integer plan(Partner node, String name) {
        return tuitionPlanService.save(new SaveTuitionPlanRequest(null, name, TuitionChargeType.PER_SESSION,
                12, null, BigDecimal.valueOf(300_000), "VND", null), node.getId()).id();
    }

    @Test
    @DisplayName("Website trung tâm: chỉ gói bật 'Hiện trên website', kèm tên chi nhánh; sửa giá giữ cờ")
    void centerWebsiteListsPublicTuitionPlans() {
        Partner center = websiteCenter("Tuit");
        Partner branch = branchOf(center, "Q1");
        Integer shown = plan(branch, "Gói 12 buổi");
        plan(branch, "Gói nội bộ");
        tuitionPlanService.setShowOnWebsite(shown, true, branch.getId());

        var plans = tenantService.getTenantBySlug(center.getSlug(), "vi").tuitionPlans();
        assertThat(plans).singleElement().satisfies(p -> {
            assertThat(p.name()).isEqualTo("Gói 12 buổi");
            assertThat(p.branchName()).isEqualTo(branch.getName());
            assertThat(p.amount()).isEqualByComparingTo("3600000");
        });

        Integer edited = tuitionPlanService.save(new SaveTuitionPlanRequest(shown, "Gói 12 buổi", TuitionChargeType.PER_SESSION,
                12, null, BigDecimal.valueOf(350_000), "VND", null), branch.getId()).id();
        assertThat(tenantService.getTenantBySlug(center.getSlug(), "vi").tuitionPlans())
                .extracting(PublicTuitionPlan::id).containsExactly(edited);
    }

    @Test
    @DisplayName("Lễ tân không bật 'Hiện trên website' được (403)")
    void receptionCannotPublishPlans() throws Exception {
        Partner center = websiteCenter("TuitR");
        Partner branch = branchOf(center, "Q3");
        Integer id = plan(branch, "Gói");

        int status = mockMvc.perform(post("/api/partner/tuition-plans/" + id + "/website?show=true")
                        .header("Authorization", bearer(staffOf(branch, com.moovpark.moovparkbackend.models.enums.StaffRole.RECEPTION))))
                .andReturn().getResponse().getStatus();
        assertEquals(403, status);
    }
}
