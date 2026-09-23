package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * ROLE-AUDIT Đợt F5 (23/09/2026) — quyết định nghiệp vụ (i)/(ii): RECEPTION/SALES
 * bị bỏ quyền GHI trên 4 endpoint nhạy cảm của {@code StudentController} (đổi
 * trạng thái, rút khỏi lớp, nhập hàng loạt 2 biến thể), còn CENTER/COMPLEX/
 * PARTNER/ACADEMIC — khớp đúng khuôn {@code ClassController} đã làm ở P0-13
 * (xem {@code P013ClassScheduleWriteRestrictionIT}). ĐỌC không đổi (vẫn
 * {@code Endpoints.CORE_SCHOOL_ROUTES}, 6 vai trò).
 *
 * <p>P0-12 (Đợt D) từng để ngỏ đúng việc này — "bulk-assign xoá hẳn... xử lý
 * riêng ở P0-12 mục 2" — nay chốt xong. {@code P012StudentImportClassColumnIT}
 * (cơ chế hẹp hơn, chỉ chặn cột Lớp) đã cập nhật cùng đợt vì bị nuốt bởi chặn
 * rộng hơn này.</p>
 */
class P0F5StudentWriteRestrictionIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("F5a: SALES không đổi được trạng thái học viên — PATCH /{id}/status phải 403")
    void salesCannotToggleStatus() throws Exception {
        Partner center = rootCenter("F5A");
        User sales = staffOf(center, StaffRole.SALES);
        Student student = studentOf(center, null);

        MvcResult r = mockMvc.perform(patch("/api/partner/students/" + student.getId() + "/status")
                        .param("status", "No longer studying")
                        .header("Authorization", bearer(sales)))
                .andReturn();

        System.out.println("[F5a] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "SALES phải bị chặn đổi trạng thái học viên (Đợt F5, quyết định (i)) — chỉ CENTER/COMPLEX/"
                        + "PARTNER/ACADEMIC được đổi.");
    }

    @Test
    @DisplayName("F5b: RECEPTION không rút được học viên khỏi lớp — POST /withdraw phải 403")
    void receptionCannotWithdraw() throws Exception {
        Partner center = rootCenter("F5B");
        User reception = staffOf(center, StaffRole.RECEPTION);
        Student student = studentOf(center, null);

        String body = "{\"studentId\":" + student.getId() + ",\"classIds\":[1]}";
        MvcResult r = mockMvc.perform(post("/api/partner/students/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[F5b] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "RECEPTION phải bị chặn rút học viên khỏi lớp (Đợt F5, quyết định (i)) — chỉ CENTER/COMPLEX/"
                        + "PARTNER/ACADEMIC được rút.");
    }

    @Test
    @DisplayName("F5c: SALES không nhập hàng loạt được — POST /import phải 403")
    void salesCannotImport() throws Exception {
        Partner center = rootCenter("F5C");
        User sales = staffOf(center, StaffRole.SALES);

        MvcResult r = mockMvc.perform(multipart("/api/partner/students/import")
                        .file(new MockMultipartFile("file", "import.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[]{1, 2, 3}))
                        .header("Authorization", bearer(sales)))
                .andReturn();

        System.out.println("[F5c] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "SALES phải bị chặn nhập hàng loạt học viên (Đợt F5, quyết định (ii)) — chỉ CENTER/COMPLEX/"
                        + "PARTNER/ACADEMIC được nhập.");
    }

    @Test
    @DisplayName("F5d: RECEPTION không dùng được bản soát lỗi trước khi nhập — POST /import/annotated phải 403")
    void receptionCannotUseAnnotatedImport() throws Exception {
        Partner center = rootCenter("F5D");
        User reception = staffOf(center, StaffRole.RECEPTION);

        MvcResult r = mockMvc.perform(multipart("/api/partner/students/import/annotated")
                        .file(new MockMultipartFile("file", "import.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[]{1, 2, 3}))
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[F5d] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "RECEPTION phải bị chặn bản soát lỗi import (Đợt F5, quyết định (ii)) — cùng ngưỡng quyền với "
                        + "/import, không có đường lách qua bản soát lỗi.");
    }

    @Test
    @DisplayName("F5e: SALES/RECEPTION vẫn ĐỌC được danh sách học viên — GET phải 200 (không bị siết nhầm)")
    void salesCanStillReadStudents() throws Exception {
        Partner center = rootCenter("F5E");
        User sales = staffOf(center, StaffRole.SALES);

        MvcResult r = mockMvc.perform(get("/api/partner/students")
                        .header("Authorization", bearer(sales)))
                .andReturn();

        System.out.println("[F5e] status=" + r.getResponse().getStatus());
        assertEquals(200, r.getResponse().getStatus(),
                "SALES phải VẪN đọc được danh sách học viên — Đợt F5 chỉ bỏ 4 quyền GHI cụ thể, không đụng ĐỌC.");
    }
}
