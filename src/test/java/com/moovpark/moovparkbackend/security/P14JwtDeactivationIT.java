package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/**
 * P1-4 (ROLE-AUDIT PHẦN 4) — khoá nhân viên phải vô hiệu NGAY JWT cũ đang cầm, không
 * chờ hết hạn tự nhiên.
 *
 * <p>Trước sửa: {@code JwtAuthenticationFilter} chỉ kiểm chữ ký + hết hạn
 * ({@code jwtService.isTokenValid}) — không hề đọc {@code userDetails.isEnabled()}
 * (map từ {@code users.is_active}) hay {@code staff.isActive}. Thêm nữa,
 * {@code StaffServiceImpl.toggleStatus} vốn chỉ đổi {@code staffs.is_active}, KHÔNG
 * đồng bộ {@code users.is_active} — nên dù filter có kiểm {@code isEnabled()} đi nữa,
 * {@code users.is_active} vẫn mãi {@code true}, không phát hiện được nhân viên vừa bị
 * khoá.</p>
 */
class P14JwtDeactivationIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("P1-4: khoá nhân viên (toggle-status) -> request tiếp theo bằng token cũ phải 401")
    void deactivatingStaffInvalidatesTheirExistingToken() throws Exception {
        Partner center = rootCenter("A");
        User owner = ownerUserOf(center);
        User receptionUser = staffOf(center, StaffRole.RECEPTION);
        Staff staff = staffRepository.findByUserId(receptionUser.getId()).orElseThrow();
        String staffOldToken = bearer(receptionUser);

        // Trước khi khoá: token còn dùng được bình thường.
        MvcResult before = mockMvc.perform(get("/api/partners/me/capabilities")
                        .header("Authorization", staffOldToken))
                .andReturn();
        assertEquals(200, before.getResponse().getStatus(),
                "Trước khi khoá, token của nhân viên phải còn dùng được.");

        // Chủ trường khoá nhân viên.
        MvcResult toggle = mockMvc.perform(patch(
                        "/api/partners/" + center.getId() + "/staff/" + staff.getId() + "/toggle-status")
                        .header("Authorization", bearer(owner)))
                .andReturn();
        assertEquals(200, toggle.getResponse().getStatus(), "Chủ trường phải khoá được nhân viên.");
        assertFalse(staffRepository.findById(staff.getId()).orElseThrow().isActive(),
                "staffs.is_active phải là false sau toggle-status.");

        // Cùng token CŨ (chưa hết hạn) gọi lại — phải bị chặn ngay ở tầng xác thực (401),
        // không phải rơi xuống tầng phân quyền (403) hay vẫn qua được (200).
        MvcResult after = mockMvc.perform(get("/api/partners/me/capabilities")
                        .header("Authorization", staffOldToken))
                .andReturn();
        System.out.println("[P1-4] status=" + after.getResponse().getStatus() + " body=" + body(after));
        assertEquals(401, after.getResponse().getStatus(),
                "Token cũ của nhân viên đã bị khoá phải bị từ chối ở tầng xác thực (401) ngay lập tức, "
                        + "không chờ token tự hết hạn.");
    }
}
