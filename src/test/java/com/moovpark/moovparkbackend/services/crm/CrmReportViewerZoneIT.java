package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** `/me.viewerZone` là nguồn múi giờ cho kỳ báo cáo; báo cáo phải trả cùng zone. */
class CrmReportViewerZoneIT extends CrmScopeTestSupport {

    @Autowired CrmMetaService metaService;
    @Autowired CrmReportService reportService;

    @Test
    @DisplayName("/me.viewerZone: VN là Asia/Ho_Chi_Minh, SG là Asia/Singapore, không vùng thì lấy zone mặc định")
    void meAndReportShareTheSameViewerZone() {
        User vn = user("VN", UserRole.SYSTEM_SALES);
        territory(vn, "VN", UserRole.SYSTEM_SALES, false);
        User sg = user("SG", UserRole.SYSTEM_SALES);
        territory(sg, "SG", UserRole.SYSTEM_SALES, false);
        User none = user("Không vùng", UserRole.SYSTEM_MARKETING);

        assertEquals("Asia/Ho_Chi_Minh", metaService.me(vn).viewerZone());
        assertEquals("Asia/Singapore", metaService.me(sg).viewerZone());
        assertEquals("Asia/Ho_Chi_Minh", metaService.me(none).viewerZone());

        LocalDate from = LocalDate.of(2026, 3, 1);
        LocalDate to = LocalDate.of(2026, 3, 31);
        assertEquals(metaService.me(vn).viewerZone(),
                reportService.pipeline(vn, guard.scopeOf(vn), from, to, null, null).meta().period().zone());
        assertEquals(metaService.me(sg).viewerZone(),
                reportService.pipeline(sg, guard.scopeOf(sg), from, to, null, null).meta().period().zone());
    }
}
