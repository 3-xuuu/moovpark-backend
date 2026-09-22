package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P0-13 (ROLE-AUDIT PHẦN 4) — RECEPTION/SALES bị bỏ QUYỀN GHI lớp/lịch, giữ nguyên
 * quyền ĐỌC. Trước sửa: cả 2 route group ({@code CORE_SCHOOL_ROUTES} cho
 * {@code ClassController}, class-level {@code @PreAuthorize} của
 * {@code ScheduleController}) cho RECEPTION/SALES quyền GHI y hệt CENTER/ACADEMIC —
 * không có gì phân biệt đọc/ghi cho 2 role này.
 *
 * <p>Cố tình KHÔNG đụng {@code /api/partner/students/**} (P0-12, cùng
 * {@code CORE_SCHOOL_ROUTES}) — anh dặn rõ P0-12 chờ chốt nghiệp vụ riêng, không
 * thuộc phạm vi Đợt C.</p>
 */
class P013ClassScheduleWriteRestrictionIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("P0-13a: RECEPTION không tạo được lớp mới — POST /api/partner/classes phải 403")
    void receptionCannotCreateClass() throws Exception {
        Partner center = rootCenter("A");
        User reception = staffOf(center, StaffRole.RECEPTION);

        String body = "{\"className\":\"Lớp thử P0-13 " + uid() + "\"}";

        MvcResult r = mockMvc.perform(post("/api/partner/classes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P0-13a] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "RECEPTION phải bị chặn ghi lớp (P0-13) — chỉ CENTER/COMPLEX/PARTNER/ACADEMIC được tạo lớp.");
    }

    @Test
    @DisplayName("P0-13b: RECEPTION vẫn ĐỌC được danh sách lớp — GET /api/partner/classes phải 200 (không bị siết nhầm)")
    void receptionCanStillReadClasses() throws Exception {
        Partner center = rootCenter("B");
        User reception = staffOf(center, StaffRole.RECEPTION);

        MvcResult r = mockMvc.perform(get("/api/partner/classes")
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P0-13b] status=" + r.getResponse().getStatus());
        assertEquals(200, r.getResponse().getStatus(),
                "RECEPTION phải VẪN đọc được danh sách lớp — P0-13 chỉ bỏ quyền GHI, không đụng ĐỌC.");
    }

    @Test
    @DisplayName("P0-13c: SALES không xoá được lịch học — DELETE /api/schedules/{id} phải 403")
    void salesCannotDeleteSchedule() throws Exception {
        Partner center = rootCenter("C");
        User sales = staffOf(center, StaffRole.SALES);
        ClassEntity clazz = classOf(center);
        ClassSchedule schedule = scheduleOf(clazz, null, center.getId());

        MvcResult r = mockMvc.perform(delete("/api/schedules/" + schedule.getId())
                        .header("Authorization", bearer(sales)))
                .andReturn();

        System.out.println("[P0-13c] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "SALES phải bị chặn xoá lịch (P0-13) — chỉ CENTER/COMPLEX/PARTNER/ACADEMIC được ghi lịch.");
    }

    @Test
    @DisplayName("P0-13d: SALES vẫn ĐỌC được lịch theo lớp — GET /api/schedules/by-class/{id} phải 200")
    void salesCanStillReadSchedule() throws Exception {
        Partner center = rootCenter("D");
        User sales = staffOf(center, StaffRole.SALES);
        ClassEntity clazz = classOf(center);

        MvcResult r = mockMvc.perform(get("/api/schedules/by-class/" + clazz.getId())
                        .header("Authorization", bearer(sales)))
                .andReturn();

        System.out.println("[P0-13d] status=" + r.getResponse().getStatus());
        assertEquals(200, r.getResponse().getStatus(),
                "SALES phải VẪN đọc được lịch — P0-13 chỉ bỏ quyền GHI, không đụng ĐỌC.");
    }
}
