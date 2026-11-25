package com.moovpark.moovparkbackend;

import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.TenantPurgeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** TC-M-18 / TC-I-14: tenant hard-purge after the retention window (real Postgres, Flyway schema). */
@SpringBootTest
@ActiveProfiles("test")
class TenantPurgeIT {

    @Autowired TenantPurgeService purge;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean FileService fileService;
    @MockitoBean AiServiceClient ai;

    @Test
    @DisplayName("Purge sau 30 ngày: xoá nội dung/file/KB, giữ hoá đơn + báo cáo đã ký, ẩn danh PII, có audit; chạy lại không đổi")
    void purgesAfterRetentionKeepsAccountingAndAnonymises() throws Exception {
        when(ai.listKbDocuments(any())).thenReturn(new ObjectMapper().readTree("[{\"id\":\"doc-1\"}]"));
        String tag = UUID.randomUUID().toString().substring(0, 8);
        int userId = jdbc.queryForObject("INSERT INTO users (username, password, email, full_name, phone_number, is_active) "
                + "VALUES (?, 'x', ?, 'Owner Real', '0900', true) RETURNING id", Integer.class, "u-" + tag, tag + "@x.test");
        int root = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, user_id, email, phone, status) "
                + "VALUES ('IT Tenant', 'CENTER', false, 'ROOT', ?, 'c@x.test', '091', 'ACTIVATE') RETURNING id", Integer.class, userId);
        int otherRoot = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by) "
                + "VALUES ('Other Tenant', 'CENTER', false, 'ROOT') RETURNING id", Integer.class);
        int student = jdbc.queryForObject("INSERT INTO students (full_name, root_tenant_id, date_of_birth) VALUES ('Real Child', ?, '2015-06-15') RETURNING id", Integer.class, root);
        int otherStudent = jdbc.queryForObject("INSERT INTO students (full_name, root_tenant_id) VALUES ('Other Child', ?) RETURNING id", Integer.class, otherRoot);
        int signed = jdbc.queryForObject("INSERT INTO reports (period_type, root_tenant_id, student_id, status, comment, file_url) VALUES ('SESSION', ?, ?, 'APPROVED', 'pii text', '/files/signed.pdf') RETURNING id", Integer.class, root, student);
        int draft = jdbc.queryForObject("INSERT INTO reports (period_type, root_tenant_id, student_id, status, file_url) VALUES ('SESSION', ?, ?, 'DRAFT', '/files/draft.pdf') RETURNING id", Integer.class, root, student);
        int invoice = jdbc.queryForObject("INSERT INTO invoices (partner_id, invoice_requested, amount, invoice_email, sender_name, company_name, tax_code, status) VALUES (?, true, 500000, 'buyer@x.test', 'Nguyen Van A', 'Cty ABC', '0123456789', 'CONFIRMED') RETURNING id", Integer.class, root);
        jdbc.update("INSERT INTO notifications (partner_id) VALUES (?)", root);
        jdbc.update("INSERT INTO notifications (partner_id) VALUES (?)", otherRoot);
        long requestId = jdbc.queryForObject("INSERT INTO tenant_deletion_requests (root_tenant_id, requested_by_user_id, status, due_at, resolved_at) "
                + "VALUES (?, ?, 'APPROVED', ?, ?) RETURNING id", Long.class, root, userId, LocalDateTime.now(), LocalDateTime.now().minusDays(31));

        int n = purge.purgeDue(LocalDateTime.now());
        assertThat(n).isGreaterThanOrEqualTo(1);

        assertThat(jdbc.queryForObject("SELECT purged_at IS NOT NULL FROM tenant_deletion_requests WHERE id = ?", Boolean.class, requestId)).isTrue();
        assertThat(jdbc.queryForObject("SELECT purge_error FROM tenant_deletion_requests WHERE id = ?", String.class, requestId)).isNull();
        // deleted
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE partner_id = ?", Integer.class, root)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM reports WHERE id = ?", Integer.class, draft)).isZero();
        verify(fileService).deleteFile("/files/draft.pdf");
        verify(fileService).deleteFile("/files/signed.pdf");
        verify(ai).deleteKbDocument(root, "doc-1");
        // kept + anonymised
        assertThat(jdbc.queryForObject("SELECT count(*) FROM reports WHERE id = ? AND comment IS NULL AND file_url IS NULL", Integer.class, signed)).isEqualTo(1);
        assertThat(jdbc.queryForMap("SELECT invoice_email, sender_name, company_name, tax_code, amount FROM invoices WHERE id = ?", invoice))
                .containsEntry("invoice_email", null).containsEntry("sender_name", null)
                .containsEntry("company_name", "Cty ABC").containsEntry("tax_code", "0123456789");
        assertThat(jdbc.queryForObject("SELECT full_name FROM students WHERE id = ?", String.class, student)).isEqualTo("Học viên đã xoá #" + student);
        assertThat(jdbc.queryForObject("SELECT date_of_birth::text FROM students WHERE id = ?", String.class, student)).isEqualTo("2015-01-01");
        assertThat(jdbc.queryForMap("SELECT email, phone_number, is_active, username FROM users WHERE id = ?", userId))
                .containsEntry("email", null).containsEntry("phone_number", null)
                .containsEntry("is_active", false).containsEntry("username", "purged-user-" + userId);
        assertThat(jdbc.queryForObject("SELECT name FROM partners WHERE id = ?", String.class, root)).isEqualTo("Tenant đã xoá #" + root);
        // other tenant untouched
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE partner_id = ?", Integer.class, otherRoot)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT full_name FROM students WHERE id = ?", String.class, otherStudent)).isEqualTo("Other Child");
        // audit
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE path = ? AND actor_username = 'system:tenant-purge' AND status_code = 200",
                Integer.class, "/jobs/tenant-purge/" + requestId)).isEqualTo(1);
        // idempotent: second run does nothing
        assertThat(purge.purgeDue(LocalDateTime.now())).isZero();
    }

    @Test
    @DisplayName("Một file xoá lỗi không chặn các file còn lại; request chưa được đánh dấu purged để lần sau thử lại (code review 25/11)")
    void oneFailingFile_doesNotStopTheOthers() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        int userId = jdbc.queryForObject("INSERT INTO users (username, password, is_active) VALUES (?, 'x', true) RETURNING id", Integer.class, "f-" + tag);
        int root = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, user_id) VALUES ('Flaky Files Tenant', 'CENTER', false, 'ROOT', ?) RETURNING id", Integer.class, userId);
        int student = jdbc.queryForObject("INSERT INTO students (full_name, root_tenant_id) VALUES ('Child', ?) RETURNING id", Integer.class, root);
        String bad = "/files/" + tag + "-bad.pdf", good = "/files/" + tag + "-good.pdf";
        jdbc.update("INSERT INTO reports (period_type, root_tenant_id, student_id, status, file_url) VALUES ('SESSION', ?, ?, 'DRAFT', ?)", root, student, bad);
        jdbc.update("INSERT INTO reports (period_type, root_tenant_id, student_id, status, file_url) VALUES ('SESSION', ?, ?, 'DRAFT', ?)", root, student, good);
        long requestId = jdbc.queryForObject("INSERT INTO tenant_deletion_requests (root_tenant_id, requested_by_user_id, status, due_at, resolved_at) "
                + "VALUES (?, ?, 'APPROVED', ?, ?) RETURNING id", Long.class, root, userId, LocalDateTime.now(), LocalDateTime.now().minusDays(31));
        org.mockito.Mockito.doThrow(new RuntimeException("storage unavailable")).when(fileService).deleteFile(bad);

        purge.purge(requestId);

        verify(fileService).deleteFile(good); // still attempted although the other URL failed
        assertThat(jdbc.queryForObject("SELECT purged_at IS NULL FROM tenant_deletion_requests WHERE id = ?", Boolean.class, requestId)).isTrue();
        assertThat(jdbc.queryForObject("SELECT purge_error LIKE '%storage unavailable%' FROM tenant_deletion_requests WHERE id = ?", Boolean.class, requestId)).isTrue();
    }

    @Test
    @DisplayName("Trong thời hạn 30 ngày thì KHÔNG purge")
    void doesNotPurgeInsideRetentionWindow() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        int userId = jdbc.queryForObject("INSERT INTO users (username, password, is_active) VALUES (?, 'x', true) RETURNING id", Integer.class, "w-" + tag);
        int root = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, user_id) VALUES ('Young Tenant', 'CENTER', false, 'ROOT', ?) RETURNING id", Integer.class, userId);
        jdbc.update("INSERT INTO notifications (partner_id) VALUES (?)", root);
        long requestId = jdbc.queryForObject("INSERT INTO tenant_deletion_requests (root_tenant_id, requested_by_user_id, status, due_at, resolved_at) "
                + "VALUES (?, ?, 'APPROVED', ?, ?) RETURNING id", Long.class, root, userId, LocalDateTime.now(), LocalDateTime.now().minusDays(29));
        purge.purgeDue(LocalDateTime.now());
        assertThat(jdbc.queryForObject("SELECT purged_at IS NULL FROM tenant_deletion_requests WHERE id = ?", Boolean.class, requestId)).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE partner_id = ?", Integer.class, root)).isEqualTo(1);
        verify(fileService, never()).deleteFile(eq("/files/draft.pdf-never"));
    }
}
