package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * V136 là migration tay; Flyway không chạy rollback. Giữ script rollback trong chính file để người vận hành có thể chạy
 * khi phải quay lại 7a, và test này chặn việc vô tình để lại placeholder "..." hoặc bỏ quên ràng buộc cũ.
 */
class CrmSequenceMigrationTest {

    private static String migration() throws Exception {
        try (InputStream in = CrmSequenceMigrationTest.class.getResourceAsStream(
                "/db/migration/V136__crm_sequence_auto_email.sql")) {
            assertTrue(in != null, "không thấy V136 trên classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("V136: FK template không SET NULL, pause check gắn status, rollback đầy đủ không placeholder")
    void rollbackIsExecutable() throws Exception {
        String sql = migration();
        assertTrue(sql.contains("REFERENCES crm_templates(id) ON DELETE RESTRICT"));
        assertTrue(sql.contains("status = 'PAUSED' AND pause_reason IS NOT NULL AND paused_at IS NOT NULL"));

        String rollback = sql.substring(sql.indexOf("5) Rollback"));
        assertTrue(rollback.contains("DROP INDEX IF EXISTS idx_crm_messages_sequence_outbox;"));
        assertTrue(rollback.contains("DROP INDEX IF EXISTS idx_crm_messages_sequence_owner_day;"));
        assertTrue(rollback.contains("ADD CONSTRAINT ck_crm_sequence_step_runs_status"));
        assertTrue(rollback.contains("ADD CONSTRAINT ck_crm_sequence_enrollments_pause"));
        assertTrue(rollback.contains("ADD CONSTRAINT ck_crm_sequence_enrollments_pause_until"));
        assertTrue(rollback.contains("ALTER COLUMN pause_reason TYPE VARCHAR(16);"));
        assertTrue(rollback.contains("DELETE FROM crm_sequence_steps WHERE kind = 'AUTO_EMAIL';"));
        assertFalse(rollback.contains("..."), "rollback không được còn placeholder");
    }
}
