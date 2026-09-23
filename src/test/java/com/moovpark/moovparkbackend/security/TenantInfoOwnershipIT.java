package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/**
 * Đợt E, Bước 1 MỤC 0 — {@code /api/partner/tenant-info/**} + {@code /api/partner/
 * legal-pages} (PublicTenantController, phần ADMIN) trước đây rơi vào
 * {@code anyRequest().authenticated()}: KHÔNG vai trò nào được khai, bất kỳ nhân
 * sự nào (kể cả GATE_SCANNER) sửa/xuất bản được trang landing của trường mình —
 * miễn tenant đủ điều kiện gói (xem dưới).
 *
 * <p><b>Fixture PHẢI dùng {@code PartnerType.COMPLEX}</b>, không phải
 * {@code rootCenter()} (CENTER/"PRO") — service {@code TenantServiceImpl.
 * assertCanManageTenantPage} đã có sẵn 1 lớp chặn KHÁC, sớm hơn: "Chỉ tài khoản
 * Complex (hoặc Center gói Hyper License) mới được cấu hình trang public" (400,
 * không phải 403, không phân biệt vai trò). CENTER gói PRO thường bị chặn ở lớp
 * đó cho MỌI vai trò — dùng fixture đó sẽ không bao giờ chạm tới lỗ hổng vai trò
 * thật đang cần vá. Phát hiện được vì lần chạy đỏ đầu tiên trả 400 y hệt cho cả
 * GATE_SCANNER lẫn owner, tức bài test cũ (rootCenter) sai fixture chứ không phải
 * code đã an toàn.</p>
 *
 * <p><b>Về "sở hữu" (yêu cầu gốc: trung tâm A sửa được trang trung tâm B phải
 * 403):</b> đọc kỹ code xác nhận KHÔNG có vector đó — mọi method đều tự suy
 * {@code partnerId} từ {@code partnerService.findByUserId(caller)}, không có
 * method nào nhận {@code partnerId}/{@code slug} target từ client để chọn TRUNG
 * TÂM khác. Test {@link #centerAOwnerNeverAffectsCenterBTenantInfo} vẫn viết
 * đúng như yêu cầu — không phải vì có lỗ hổng cần vá, mà để KHOÁ bất biến này lại
 * thành regression test. Vấn đề THẬT sự cần vá ở đây là VAI TRÒ, xem
 * {@link #gateScannerCannotEditTenantLandingDraft}.</p>
 */
class TenantInfoOwnershipIT extends RoleAuditTestSupport {

    /** COMPLEX root — đủ điều kiện {@code TenantServiceImpl.canHaveTenantPage} bất kể plan. */
    private Partner rootComplex(String name) {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        Partner p = Partner.builder()
                .name(name + "-" + uid())
                .type(PartnerType.COMPLEX)
                .userId(owner.getId())
                .status(PartnerStatus.ACTIVATE)
                .planName("Enterprise")
                .build();
        return partnerRepository.save(p);
    }

    @Test
    @DisplayName("Nhân viên bảo vệ cổng (GATE_SCANNER) sửa draft landing page của trường -> 403")
    void gateScannerCannotEditTenantLandingDraft() throws Exception {
        Partner root = rootComplex("TenantInfoA");
        User gateScanner = staffOf(root, StaffRole.GATE_SCANNER);

        MvcResult r = mockMvc.perform(patch("/api/partner/tenant-info/draft")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"landingCopy\":{\"hero.title\":\"hacked\"}}")
                        .header("Authorization", bearer(gateScanner)))
                .andReturn();

        System.out.println("[TenantInfo] gate-scanner status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "GATE_SCANNER không thuộc TENANT_INFO_ROUTES (CENTER/COMPLEX) -> phải bị chặn ở tầng Security.");
    }

    @Test
    @DisplayName("Chủ trường A không bao giờ đụng được tenant-info của trường B (khoá bất biến, không phải vá lỗ hổng)")
    void centerAOwnerNeverAffectsCenterBTenantInfo() throws Exception {
        Partner centerA = rootComplex("TenantInfoB-A");
        Partner centerB = rootComplex("TenantInfoB-B");
        User ownerA = ownerUserOf(centerA);
        User ownerB = ownerUserOf(centerB);

        MvcResult saveA = mockMvc.perform(patch("/api/partner/tenant-info/draft")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"landingCopy\":{\"hero.title\":\"CENTER_A_ONLY_DRAFT_MARKER\"}}")
                        .header("Authorization", bearer(ownerA)))
                .andReturn();
        assertEquals(200, saveA.getResponse().getStatus(), "Chủ A tự sửa draft của chính mình phải thành công.");
        // KHÔNG assert nội dung marker trong body của chính saveA ở đây — phát hiện phụ
        // ngoài phạm vi Đợt E MỤC 0: buildAdminInfo() đọc partner.getTenantSetting()
        // (quan hệ nạp SẴN từ lúc findPartner() đầu hàm saveDraft), không phải bản ghi
        // TenantSetting vừa tạo mới trong CHÍNH lần gọi đầu tiên — lần đầu tạo draft cho
        // 1 tenant chưa từng có TenantSetting thì response saveDraft trả không kịp phản
        // ánh y hệt request vừa gửi. Ghi vào log (Đợt E MỤC 0), không sửa ở đây — không
        // liên quan phân quyền/vai trò, và không phải hành vi phần "sở hữu" đang kiểm.

        MvcResult readB = mockMvc.perform(get("/api/partner/tenant-info")
                        .header("Authorization", bearer(ownerB)))
                .andReturn();
        assertEquals(200, readB.getResponse().getStatus());
        System.out.println("[TenantInfo] centerB tenant-info=" + body(readB));
        assertFalse(body(readB).contains("CENTER_A_ONLY_DRAFT_MARKER"),
                "Draft của trường A tuyệt đối không được lộ sang trường B.");
    }

    @Test
    @DisplayName("Chủ trường sửa draft landing page của chính mình -> vẫn được (không đổi hành vi)")
    void ownerCanEditOwnTenantLandingDraft() throws Exception {
        Partner root = rootComplex("TenantInfoC");
        User owner = ownerUserOf(root);

        MvcResult r = mockMvc.perform(patch("/api/partner/tenant-info/draft")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"landingCopy\":{\"hero.title\":\"ok\"}}")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[TenantInfo] owner status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus());
    }
}
