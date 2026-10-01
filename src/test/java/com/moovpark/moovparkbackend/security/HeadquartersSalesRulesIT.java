package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.TuitionPlanRequests.SaveTuitionPlanRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.AiContextService;
import com.moovpark.moovparkbackend.services.TuitionPlanService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Chốt 2026-10-01 (docs/ROLE_FUNCTION_MAP.md §11.22):
 * <ul>
 *   <li>trụ sở CENTER không tổ chức sự kiện riêng — phải chọn chi nhánh tổ chức; tổ hợp vẫn tự tổ chức;</li>
 *   <li>Moov AI chỉ báo cho khách chưa đăng nhập học phí trung tâm đã công khai (cờ publicListed).</li>
 * </ul>
 */
class HeadquartersSalesRulesIT extends RoleAuditTestSupport {

    @Autowired AiContextService aiContextService;
    @Autowired TuitionPlanService tuitionPlanService;

    private Partner rootComplex(String name) {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        return partnerRepository.save(Partner.builder()
                .name(name + "-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("PRO").build());
    }

    private int createEvent(Partner as, Integer partnerId) throws Exception {
        return mockMvc.perform(post("/api/events?partnerId=" + partnerId)
                        .header("Authorization", bearer(ownerUserOf(as)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Ngày hội " + uid() + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("Sự kiện: trụ sở CENTER phải chọn chi nhánh; chi nhánh nhượng quyền chỉ xem; tổ hợp tự tổ chức")
    void headquartersEventsNeedAHostBranch() throws Exception {
        Partner center = rootCenter("HQev");
        Partner branch = branchOf(center, "Q1");
        Partner franchise = branchOf(center, "NQ");
        franchise.setOperatedBy(OperatedBy.THIRD_PARTY);
        partnerRepository.save(franchise);

        assertEquals(400, createEvent(center, center.getId()), "Trụ sở CENTER không tổ chức sự kiện riêng.");
        assertEquals(201, createEvent(center, branch.getId()));
        assertEquals(403, createEvent(center, franchise.getId()), "Đơn vị đối tác: trụ sở chỉ xem.");
        assertEquals(201, createEvent(franchise, franchise.getId()), "Chủ chi nhánh nhượng quyền tự tổ chức.");

        Partner complex = rootComplex("HQevC");
        assertEquals(201, createEvent(complex, complex.getId()), "Tổ hợp là địa điểm — tự tổ chức sự kiện.");
    }

    @Test
    @DisplayName("Moov AI: học phí trung tâm chỉ 'publicListed' khi bật Hiện trên website; tổ hợp luôn public")
    void aiTuitionCarriesThePublicFlag() {
        Partner center = rootCenter("HQai");
        center.setSlug("hqai-" + uid().toLowerCase());
        partnerRepository.save(center);
        Integer planId = tuitionPlanService.save(new SaveTuitionPlanRequest(null, "Gói 12 buổi", TuitionChargeType.ONE_TIME,
                12, BigDecimal.valueOf(3_600_000), null, "VND", null), center.getId()).id();

        assertThat(aiContextService.getTuitionPlans(center.getId(), "vi").data())
                .singleElement().satisfies(p -> assertThat(p.publicListed()).isFalse());
        tuitionPlanService.setShowOnWebsite(planId, true, center.getId());
        assertThat(aiContextService.getTuitionPlans(center.getId(), "vi").data())
                .singleElement().satisfies(p -> assertThat(p.publicListed()).isTrue());

        Partner complex = rootComplex("HQaiC");
        complex.setSlug("hqaic-" + uid().toLowerCase());
        partnerRepository.save(complex);
        tuitionPlanService.save(new SaveTuitionPlanRequest(null, "Gói tổ hợp", TuitionChargeType.ONE_TIME,
                8, BigDecimal.valueOf(1_000_000), null, "VND", null), complex.getId());
        assertThat(aiContextService.getTuitionPlans(complex.getId(), "vi").data())
                .singleElement().satisfies(p -> assertThat(p.publicListed()).isTrue());
    }
}
