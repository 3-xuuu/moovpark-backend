package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.services.AiContextService;
import com.moovpark.moovparkbackend.services.TenantService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * P4.6 (docs/ROLE_FUNCTION_MAP.md §11.8) + chốt 2026-10-01 — website CENTER không rao vé nào: vé cổng /
 * vé ngày chỉ có ở tổ hợp, thẻ buổi học là cấu hình vận hành (giá nạp buổi), không phải hàng trên web.
 */
class P46CenterWebsiteTicketsIT extends RoleAuditTestSupport {

    @Autowired TenantService tenantService;
    @Autowired CenterKeyConfigRepository keyConfigRepository;
    @Autowired AiContextService aiContextService;

    @Test
    @DisplayName("P4.6: website CENTER không rao vé nào, kể cả thẻ buổi học và vé cổng cũ trong DB")
    void centerWebsiteListsNoPasses() {
        Partner center = rootCenter("P46w");
        center.setSlug("p46w-" + uid().toLowerCase());
        center.setPlanName("Hyper License"); // website có sẵn trong gói
        partnerRepository.save(center);
        for (int passType = 1; passType <= 3; passType++) {
            keyConfigRepository.save(CenterKeyConfig.builder()
                    .centerId(center.getId()).partnerId(center.getId())
                    .passType(passType).price(BigDecimal.valueOf(100_000L * passType))
                    .currencyCode("VND").effectiveFrom(java.time.LocalDateTime.now()).build());
        }

        var tenant = tenantService.getTenantBySlug(center.getSlug(), "vi");

        assertThat(tenant.tickets()).isEmpty();
        // Chatbot Moov AI trên website dùng cùng luật — không rao vé nào của trung tâm.
        assertThat(aiContextService.getPricing(center.getId(), "vi").data()).isEmpty();
    }
}
