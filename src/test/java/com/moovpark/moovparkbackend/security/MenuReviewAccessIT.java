package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/**
 * Soát menu theo vai trò (docs/ROLE_FUNCTION_MAP.md, 2026-10-01):
 * lễ tân XEM hoá đơn nhưng không đánh dấu hoá đơn điện tử; chủ chi nhánh xem chi phí lương của
 * chi nhánh mình kể cả khi trụ sở trả lương thay.
 */
class MenuReviewAccessIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("Lễ tân: GET danh sách hoá đơn → 200; PATCH einvoice → 403")
    void receptionReadsInvoicesOnly() throws Exception {
        Partner center = rootCenter("MRa");
        User reception = staffOf(center, StaffRole.RECEPTION);

        int list = mockMvc.perform(get("/api/partner/invoices").header("Authorization", bearer(reception)))
                .andReturn().getResponse().getStatus();
        int mark = mockMvc.perform(patch("/api/partner/invoices/1/einvoice")
                        .header("Authorization", bearer(reception))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn().getResponse().getStatus();

        assertEquals(200, list);
        assertEquals(403, mark, "Đánh dấu hoá đơn điện tử là việc của kế toán/chủ.");
    }

    @Test
    @DisplayName("Chủ chi nhánh (trụ sở trả lương) xem chi phí lương chi nhánh; chủ root → 403")
    void branchOwnerSeesBranchPayrollCost() throws Exception {
        Partner center = rootCenter("MRb");
        Partner branch = branchOf(center, "b");

        var ok = mockMvc.perform(get("/api/partner/payroll/branch-cost")
                .header("Authorization", bearer(ownerUserOf(branch)))).andReturn();
        assertEquals(200, ok.getResponse().getStatus());
        String json = body(ok);
        assertTrue(json.contains("\"paidByHeadquarters\":true"), json);
        assertTrue(json.contains("\"months\":["), json);

        int root = mockMvc.perform(get("/api/partner/payroll/branch-cost")
                .header("Authorization", bearer(ownerUserOf(center)))).andReturn().getResponse().getStatus();
        assertEquals(403, root);
    }
}
