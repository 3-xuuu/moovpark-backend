package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.AuditLog;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.AuditLogRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * P1-10 (docs/security/ROLE-FIX-LOG.md) — kiểm chứng END-TO-END qua chain thật
 * (JWT thật, {@code AuditLogFilter} thật, {@code auditLogExecutor} @Async thật, Postgres
 * test thật) rằng GET request giờ THỰC SỰ tạo ra 1 dòng trong {@code audit_logs}, kèm
 * query string — không chỉ đúng theo unit test mock ở {@link AuditLogFilterTest}.
 *
 * <p>WHY cần cả 2 lớp test? {@link AuditLogFilterTest} khoá HÀNH VI của filter (method
 * nào log, có JWT hay không) rẻ và nhanh, nhưng mock hết @Async/DB nên không chứng
 * minh được đường dây thật (executor, entity mapping, cột query_string mới) hoạt động.
 * Trước đợt P1-10, KHÔNG có test nào (kể cả cho nhánh WRITE cũ) từng assert trực tiếp
 * vào {@code audit_logs} — filter chỉ được suy luận "chắc đúng" qua code, chưa từng
 * chứng minh bằng 1 dòng thật nằm trong bảng.</p>
 */
class AuditLogGetLoggingIT extends RoleAuditTestSupport {

    @Autowired AuditLogRepository auditLogRepository;

    @Test
    @DisplayName("P1-10: GET có JWT hợp lệ -> ghi audit_logs, kèm query string")
    void getRequest_withValidJwt_isRecordedWithQueryString() throws Exception {
        Partner root = rootCenter("AuditGet");
        User owner = ownerUserOf(root);

        MvcResult r = mockMvc.perform(get("/api/notifications?type=SYSTEM")
                        .header("Authorization", bearer(owner)))
                .andReturn();
        assertEquals(200, r.getResponse().getStatus(),
                "Endpoint dùng để kiểm phải trả 200 thật, không phải lỗi khác che lấp assert bên dưới.");

        AuditLog entry = awaitAuditLogFor(owner.getUsername(), "/api/notifications");

        assertEquals("GET", entry.getHttpMethod());
        assertEquals("type=SYSTEM", entry.getQueryString(),
                "Query string phải được ghi nguyên vẹn — đây là phần P1-10 thêm mới, "
                        + "lý do Việc 1 (ROLE-FIX-PLAN.md) trước đây không tra được gì cho các lỗ hổng dạng "
                        + "?partnerId=B.");
        assertEquals(200, entry.getStatusCode());
        assertEquals(root.getId(), entry.getActorPartnerId());
    }

    @Test
    @DisplayName("P1-10: GET không JWT (public) -> KHÔNG ghi audit_logs")
    void getRequest_withoutJwt_isNotRecorded() throws Exception {
        long before = auditLogRepository.count();

        // /api/notifications đòi hasAnyRole(...) -> không JWT sẽ 401/403 TRƯỚC khi vào
        // filter's JWT-branch, nhưng bản thân AuditLogFilter chạy TRƯỚC authorization
        // (đặt trước TrialReadOnlyFilter, xem javadoc lớp) nên phép thử đúng bản chất
        // là: filter tự thấy KHÔNG có Authorization header -> bỏ qua, không phụ thuộc
        // controller có tồn tại hay không.
        mockMvc.perform(get("/api/notifications?type=SYSTEM")).andReturn();

        // Không có async nào để đợi (không gọi audit) — chờ ngắn rồi khẳng định KHÔNG đổi,
        // thay vì assert ngay lập tức (loại trừ trường hợp có async khác ghi trùng lúc).
        Thread.sleep(300);
        assertEquals(before, auditLogRepository.count(),
                "Request không JWT không được tạo thêm dòng audit_logs nào.");
    }

    /** Đợi tối đa ~2s cho @Async record() hoàn tất, lấy dòng MỚI NHẤT khớp actor+path. */
    private AuditLog awaitAuditLogFor(String actorUsername, String path) throws InterruptedException {
        for (int i = 0; i < 40; i++) {
            List<AuditLog> page = auditLogRepository
                    .findAllByOrderByOccurredAtDesc(PageRequest.of(0, 20))
                    .getContent();
            Optional<AuditLog> match = page.stream()
                    .filter(e -> actorUsername.equals(e.getActorUsername()) && path.equals(e.getPath()))
                    .findFirst();
            if (match.isPresent()) {
                return match.get();
            }
            Thread.sleep(50);
        }
        fail("Không thấy dòng audit_logs nào cho actor=" + actorUsername + " path=" + path
                + " sau 2s — auditLogExecutor có thể chưa chạy kịp hoặc record() đã lỗi.");
        throw new IllegalStateException("unreachable");
    }
}
