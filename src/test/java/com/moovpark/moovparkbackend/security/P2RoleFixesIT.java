package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.QuotaSnapshot;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/**
 * P2 (docs/ROLE_FUNCTION_MAP.md §7) — các lỗi quyền đi qua SecurityFilterChain + method
 * security thật.
 *
 * <p>WHY gửi body HỢP LỆ cho các endpoint multipart: thiếu part bắt buộc thì Spring trả 400
 * lúc resolve tham số, TRƯỚC khi {@code @PreAuthorize} kịp chạy — test "không phải 403" sẽ
 * xanh giả dù quyền sai.</p>
 */
class P2RoleFixesIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("L6: học vụ gắn CHI NHÁNH tạo giáo viên → 403 (pool giáo viên chỉ quản ở root)")
    void branchAcademicCannotCreateTeacher() throws Exception {
        Partner root = rootCenter("P2A");
        Partner branch = branchOf(root, "P2A-branch");
        User academic = staffOf(branch, StaffRole.ACADEMIC);

        MvcResult r = mockMvc.perform(multipart("/api/partner/teachers")
                        .file(json("teacher", """
                                {"fullName":"GV Chi Nhanh","email":"gv-%s@p2.test"}""".formatted(uid())))
                        .header("Authorization", bearer(academic)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus(),
                "Học vụ chi nhánh không được tạo GV — trước đây GV bị neo rootTenantId = chi nhánh. body=" + body(r));
    }

    @Test
    @DisplayName("L9: root bật 'Kế toán' trong confirmRoles → kế toán xác nhận được (không phải 403)")
    void accountantPassesConfirmInvoiceRoute_whenRootAllowsIt() throws Exception {
        Partner root = rootCenter("P2B");
        root.setFinanceSettings(new FinanceSettings(List.of(StaffRole.RECEPTION, StaffRole.ACCOUNTANT), null, null));
        partnerRepository.save(root);
        User accountant = staffOf(root, StaffRole.ACCOUNTANT);

        MvcResult r = mockMvc.perform(multipart("/api/partner/registrations/confirm-invoice")
                        .file(json("invoice", """
                                {"registrationRequestId":987654321,"amount":100000,"paymentMethod":"CASH"}"""))
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        // Đơn không tồn tại → lỗi nghiệp vụ, nhưng KHÔNG được là 403: route + @PreAuthorize +
        // finance_settings (đã bật ACCOUNTANT) đều phải cho kế toán qua.
        assertNotEquals(403, r.getResponse().getStatus(), "body=" + body(r));
    }

    @Test
    @DisplayName("L9: cấu hình mặc định (chỉ Lễ tân) → kế toán bị chặn bởi CẤU HÌNH, không phải bởi route")
    void accountantBlockedByDefaultFinanceSettings_notByRoute() throws Exception {
        Partner root = rootCenter("P2E");
        User accountant = staffOf(root, StaffRole.ACCOUNTANT);

        MvcResult r = mockMvc.perform(multipart("/api/partner/registrations/confirm-invoice")
                        .file(json("invoice", """
                                {"registrationRequestId":987654321,"amount":100000,"paymentMethod":"CASH"}"""))
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
        assertTrue(body(r).contains("finance settings"),
                "403 phải đến từ finance_settings (tách vai trò, ROLE-AUDIT P1-12), không phải route. body=" + body(r));
    }

    @Test
    @DisplayName("L9: học vụ vẫn bị chặn ở route xác nhận thanh toán — 403")
    void academicStillBlockedFromConfirmInvoice() throws Exception {
        Partner root = rootCenter("P2C");
        User academic = staffOf(root, StaffRole.ACADEMIC);

        MvcResult r = mockMvc.perform(multipart("/api/partner/registrations/confirm-invoice")
                        .file(json("invoice", """
                                {"registrationRequestId":987654321,"amount":100000,"paymentMethod":"CASH"}"""))
                        .header("Authorization", bearer(academic)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("L14: HR đọc được plan-usage (trang Tuyển dụng cần allowRecruitment)")
    void hrCanReadPlanUsage() throws Exception {
        Partner root = rootCenter("P2D");
        User hr = staffOf(root, StaffRole.HR);
        // PlanQuotaValidator là @MockBean trong RoleAuditTestSupport → dựng snapshot đủ key.
        var quotas = new EnumMap<QuotaResource, ResolvedQuota>(QuotaResource.class);
        for (QuotaResource q : QuotaResource.values()) quotas.put(q, new ResolvedQuota(q, "PRO", -1, 0));
        var features = new EnumMap<PlanFeature, Boolean>(PlanFeature.class);
        for (PlanFeature f : PlanFeature.values()) features.put(f, true);
        when(planQuotaValidator.snapshot(any())).thenReturn(new QuotaSnapshot("PRO", quotas, features));

        MvcResult r = mockMvc.perform(get("/api/subscription/plan-usage")
                        .header("Authorization", bearer(hr)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus(), "body=" + body(r));
    }

    private static MockMultipartFile json(String part, String body) {
        return new MockMultipartFile(part, "", MediaType.APPLICATION_JSON_VALUE,
                body.getBytes(StandardCharsets.UTF_8));
    }
}
