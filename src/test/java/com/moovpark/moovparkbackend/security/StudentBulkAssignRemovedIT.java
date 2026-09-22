package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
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
 * P0-12 (ROLE-AUDIT PHẦN 4, Đợt D) — {@code POST /api/partner/students/bulk-assign}
 * xoá hẳn: 0 client (grep toàn bộ moovpark-web/-center-web/-staff-web/-family-web/
 * -teacher-web/-mobile/-mobile-rn ra rỗng — {@code studentService.bulkAssign()} ở
 * {@code student.service.ts} không có nơi nào gọi; nút "bulkAssignSchedule" ở
 * teachers-client.tsx và {@code leadRepo.bulkAssign} ở moovpark-center-web đều là
 * trùng tên, gọi API khác — xem docs/security/ROLE-FIX-LOG.md, Đợt D). Xếp lớp
 * hàng loạt qua import (cột Lớp) vẫn còn, xử lý riêng ở P0-12 mục 2.
 *
 * <p>KHÔNG assert 404: {@code StudentController} còn {@code GET/PUT "/{id}"} —
 * "bulk-assign" khớp {@code {id}} của các mapping đó, Spring thấy PATH khớp nhưng
 * METHOD (POST) không khớp → {@code HttpRequestMethodNotSupportedException} (bản
 * chất 405), KHÔNG phải "route không tồn tại" (404). Handler đó chưa có
 * {@code @ExceptionHandler} riêng trong {@code GlobalExceptionHandler} → rơi xuống
 * catch-all {@code Exception.class} → 500. Đây là lỗ hổng nhỏ tiền tồn tại (405 bị
 * báo thành 500), phát hiện khi viết test này — KHÔNG thuộc phạm vi P0-12, không
 * sửa, chỉ ghi nhận (xem ROLE-FIX-LOG.md).</p>
 */
class StudentBulkAssignRemovedIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("P0-12: /api/partner/students/bulk-assign không còn gán lớp được — không phải 200")
    void bulkAssignRouteNoLongerExists() throws Exception {
        Partner center = rootCenter("A");
        User owner = ownerUserOf(center);
        ClassEntity clazz = classOf(center);

        String body = "{\"classId\":" + clazz.getId() + ",\"studentIds\":[1]}";
        MvcResult r = mockMvc.perform(post("/api/partner/students/bulk-assign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P0-12-bulk] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertNotEquals(200, r.getResponse().getStatus(),
                "bulk-assign phải bị xoá hẳn — không còn logic nào gán học viên vào lớp qua đường này.");
        assertEquals(500, r.getResponse().getStatus(),
                "Trạng thái thực tế mong đợi: 500 (HttpRequestMethodNotSupportedException chưa có "
                        + "handler riêng, xem javadoc lớp) — không phải 404, vì \"bulk-assign\" khớp "
                        + "{id} của GET/PUT /{id} khác trong cùng controller.");
    }
}
