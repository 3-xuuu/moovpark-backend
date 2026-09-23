package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * ROLE-AUDIT P1-3 — test đặc trưng (characterization test) cho
 * {@code TeacherAssignmentController.resolveZoneId} TRƯỚC KHI refactor sang
 * {@code CallerContextService} (thay {@code partnerRepository.findByUserId}/
 * {@code staffRepository.findByUserId} gọi thẳng trong controller — vi phạm ArchUnit
 * rule mới, xem docs/security/ROLE-FIX-LOG.md Đợt E MỤC 3).
 *
 * <p>Không có test nào cho controller này trước đây — logic resolve zone (root phải
 * chọn chi nhánh + validate đúng cây, zone-leaf cố định bỏ qua param) khá tinh vi,
 * chạm biên cross-tenant trực tiếp (IDOR nếu sai). Viết test này TRƯỚC, xác nhận xanh
 * với code GỐC, rồi mới refactor — nếu refactor làm đổi hành vi, test đỏ ngay.</p>
 */
class TeacherAssignmentZoneResolutionIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("PARTNER (zone leaf) bỏ qua zoneId param, luôn dùng zone của chính mình")
    void partnerZoneLeafIgnoresRequestedZoneId() throws Exception {
        Partner root = rootCenter("ZoneA");
        Partner myZone = branchOf(root, "MyZone");
        Partner otherZone = branchOf(root, "OtherZone");
        User zoneOwner = ownerUserOf(myZone);

        // Không truyền zoneId — phải dùng zone của chính mình, không lỗi.
        MvcResult r1 = mockMvc.perform(get("/api/partner/teacher-assignments/active")
                        .header("Authorization", bearer(zoneOwner)))
                .andReturn();
        assertEquals(200, r1.getResponse().getStatus());

        // Truyền zoneId của NGƯỜI KHÁC — vẫn phải THÀNH CÔNG (party vì bị bỏ qua, dùng
        // zone của chính mình), KHÔNG dùng nhầm otherZone.
        MvcResult r2 = mockMvc.perform(get("/api/partner/teacher-assignments/active")
                        .param("zoneId", otherZone.getId().toString())
                        .header("Authorization", bearer(zoneOwner)))
                .andReturn();
        assertEquals(200, r2.getResponse().getStatus(),
                "PARTNER zone-leaf phai BO QUA zoneId param, khong duoc loi vi 'khong thuoc cay minh'.");
    }

    @Test
    @DisplayName("ACADEMIC ở root: thiếu zoneId -> 400 (bắt buộc chọn chi nhánh)")
    void rootAcademicMissingZoneIdFails() throws Exception {
        Partner root = rootCenter("ZoneB");
        User academic = staffOf(root, StaffRole.ACADEMIC);

        MvcResult r = mockMvc.perform(get("/api/partner/teacher-assignments/active")
                        .header("Authorization", bearer(academic)))
                .andReturn();

        assertEquals(400, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("ACADEMIC ở root: zoneId hợp lệ trong cây mình -> 200")
    void rootAcademicValidOwnTreeZoneIdSucceeds() throws Exception {
        Partner root = rootCenter("ZoneC");
        Partner zone = branchOf(root, "ZoneC-Branch");
        User academic = staffOf(root, StaffRole.ACADEMIC);

        MvcResult r = mockMvc.perform(get("/api/partner/teacher-assignments/active")
                        .param("zoneId", zone.getId().toString())
                        .header("Authorization", bearer(academic)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("ACADEMIC ở root: zoneId thuộc TENANT KHÁC -> 400 (chặn IDOR)")
    void rootAcademicCrossTenantZoneIdRejected() throws Exception {
        Partner rootA = rootCenter("ZoneD-A");
        Partner rootB = rootCenter("ZoneD-B");
        Partner zoneOfB = branchOf(rootB, "ZoneD-B-Branch");
        User academicA = staffOf(rootA, StaffRole.ACADEMIC);

        MvcResult r = mockMvc.perform(get("/api/partner/teacher-assignments/active")
                        .param("zoneId", zoneOfB.getId().toString())
                        .header("Authorization", bearer(academicA)))
                .andReturn();

        assertEquals(400, r.getResponse().getStatus(),
                "ACADEMIC cua root A khong duoc dung zoneId thuoc cay root B.");
    }

    @Test
    @DisplayName("ACADEMIC uỷ quyền tại 1 chi nhánh: bỏ qua zoneId param, luôn dùng chi nhánh của mình")
    void zoneScopedAcademicIgnoresRequestedZoneId() throws Exception {
        Partner root = rootCenter("ZoneE");
        Partner myZone = branchOf(root, "ZoneE-Mine");
        Partner otherZone = branchOf(root, "ZoneE-Other");
        User zoneAcademic = staffOf(myZone, StaffRole.ACADEMIC);

        MvcResult r = mockMvc.perform(get("/api/partner/teacher-assignments/active")
                        .param("zoneId", otherZone.getId().toString())
                        .header("Authorization", bearer(zoneAcademic)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus(),
                "Academic uy quyen 1 chi nhanh phai BO QUA zoneId param, dung dung chi nhanh cua minh.");
    }
}
