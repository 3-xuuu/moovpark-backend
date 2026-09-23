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
 * chất 405), KHÔNG phải "route không tồn tại" (404).
 *
 * <p><b>Cập nhật (Đợt F truy gốc, 23/09/2026):</b> lúc viết test này (P0-12, Đợt D),
 * {@code HttpRequestMethodNotSupportedException} chưa có {@code @ExceptionHandler}
 * riêng trong {@code GlobalExceptionHandler} → rơi catch-all {@code Exception.class}
 * → 500 (ghi nhận khi đó là lỗ hổng nhỏ tiền tồn tại, ngoài phạm vi P0-12, không sửa
 * ngay). Đợt F rà lại toàn bộ họ exception Spring MVC tự mang status riêng qua
 * interface {@code ErrorResponse} và vá một lần cho đủ (xem
 * {@code GlobalExceptionHandler.handleFrameworkErrorResponse}, docs/security/
 * ROLE-FIX-LOG.md) — endpoint này giờ trả đúng 405, không còn 500 nữa. Assert cập
 * nhật theo hành vi đúng.</p>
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
        assertEquals(405, r.getResponse().getStatus(),
                "Trạng thái thực tế mong đợi: 405 Method Not Allowed (HttpRequestMethodNotSupportedException, "
                        + "xem javadoc lớp) — không phải 404, vì \"bulk-assign\" khớp {id} của GET/PUT /{id} "
                        + "khác trong cùng controller; và không còn là 500 kể từ Đợt F (GlobalExceptionHandler "
                        + "giờ có handler riêng cho họ exception này).");
    }
}
