package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.response.TenantResponses.TicketBrief;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.services.TenantService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * P4.6 (docs/ROLE_FUNCTION_MAP.md §11.8) — website CENTER không rao vé cổng / vé ngày, kể cả khi
 * DB còn cấu hình cũ tạo trước khi chặn. Chỉ còn thẻ buổi học.
 */
class P46CenterWebsiteTicketsIT extends RoleAuditTestSupport {

    @Autowired TenantService tenantService;
    @Autowired CenterKeyConfigRepository keyConfigRepository;

    @Test
    @DisplayName("P4.6: website CENTER chỉ còn thẻ buổi học dù DB còn vé cổng/vé ngày cũ")
    void centerWebsiteListsSessionPassesOnly() {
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

        assertThat(tenant.tickets()).extracting(TicketBrief::passType).containsExactly(3);
    }
}
