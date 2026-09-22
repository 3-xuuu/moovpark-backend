package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * ROLE-AUDIT (Đợt D, 22/09/2026) — gộp {@code DelegationGuard.assertDelegatedOrForbidden}
 * (chỉ dùng cho MANAGE_REPORTS, xem P0-14 / {@link P014ReportDelegationIT}) vào
 * {@code assertDelegated}: TẤT CẢ 45 call site thiếu uỷ quyền chi nhánh giờ trả 403
 * (thiếu quyền) thay vì 400 (yêu cầu sai) như trước — nhất quán với chính bản chất
 * của lỗi này ("chi nhánh chưa được trung tâm bật tính năng", không phải "request
 * gửi sai định dạng").
 *
 * <p>Chọn {@code MANAGE_STAFF} (qua {@code POST /api/partners/{id}/staff}) làm đại
 * diện kiểm chứng — 1 trong 44 capability trước đây vẫn còn 400. Không lặp lại cho
 * cả 44 chỗ (cùng 1 dòng code {@code DelegationGuard.assertDelegated}, không phải
 * 44 cách triển khai khác nhau).</p>
 */
class DelegationGuardForbiddenIT extends RoleAuditTestSupport {

    /**
     * needsSystemAccount=false — không cần email/role trong request (chỉ cần
     * jobCategoryId hợp lệ để qua bean validation @NotNull, KHÔNG phải trọng tâm
     * của test này).
     */
    private Integer noAccountJobCategoryId() {
        JobCategory cat = JobCategory.builder()
                .groupCode("SUPPORT").code("SUPPORT-" + uid()).slug("support-" + uid())
                .name("Support " + uid()).needsSystemAccount(false).isActive(true)
                .build();
        return jobCategoryRepository.save(cat).getId();
    }

    @Test
    @DisplayName("Chi nhánh CHƯA được uỷ quyền MANAGE_STAFF tạo nhân sự -> 403 (không phải 400)")
    void branchOwnerWithoutStaffDelegationIsForbidden() throws Exception {
        Partner root = rootCenter("A");
        Partner branch = branchOf(root, "Z"); // KHÔNG bật delegatedCapabilities — mặc định null.
        User branchOwner = ownerUserOf(branch);
        Integer jobCategoryId = noAccountJobCategoryId();

        String body = "{\"fullName\":\"Test Staff\",\"jobCategoryId\":" + jobCategoryId + "}";
        MvcResult r = mockMvc.perform(post("/api/partners/" + branch.getId() + "/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(branchOwner)))
                .andReturn();

        System.out.println("[DelegationGuard] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "Thiếu uỷ quyền chi nhánh phải là 403 (thiếu quyền) cho MỌI capability, "
                        + "không riêng MANAGE_REPORTS — xem DelegationGuard.assertDelegated (Đợt D).");
    }

    @Test
    @DisplayName("Chủ trường (root) tạo nhân sự -> không bị chặn bởi DelegationGuard (ROOT luôn qua)")
    void rootOwnerIsNeverBlockedByDelegationGuard() throws Exception {
        Partner root = rootCenter("B");
        User owner = ownerUserOf(root);
        Integer jobCategoryId = noAccountJobCategoryId();

        String body = "{\"fullName\":\"Test Staff Root\",\"jobCategoryId\":" + jobCategoryId + "}";
        MvcResult r = mockMvc.perform(post("/api/partners/" + root.getId() + "/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[DelegationGuard] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertNotEquals(403, r.getResponse().getStatus(), "ROOT (Center/Complex) không cần uỷ quyền gì.");
    }
}
