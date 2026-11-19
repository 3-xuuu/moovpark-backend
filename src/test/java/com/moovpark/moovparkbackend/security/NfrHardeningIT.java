package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.AuditLog;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.AuditLogRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Retest production 16/11, phần I (phi chức năng): I-03 (giới hạn đăng nhập sai), I-07 (điểm danh trùng dòng),
 * I-14 (token nằm trong audit_logs).
 */
class NfrHardeningIT extends RoleAuditTestSupport {

    @Autowired AttendanceRepository attendanceRepository;
    @Autowired AuditLogRepository auditLogRepository;
    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("I-03: đăng nhập sai quá 5 lần trong 15 phút → 429 kèm Retry-After; 5 lần đầu vẫn trả như cũ")
    void repeatedLoginAttemptsAreRateLimited() throws Exception {
        String body = "{\"username\":\"brute-" + uid() + "@test.local\",\"password\":\"wrong-password\"}";
        for (int i = 1; i <= 5; i++) {
            MvcResult r = mockMvc.perform(post("/api/auth/web/login").contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
            assertThat(r.getResponse().getStatus()).as("lần %d: %s", i, body(r)).isEqualTo(200);
        }
        MvcResult blocked = mockMvc.perform(post("/api/auth/web/login").contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();

        assertThat(blocked.getResponse().getStatus()).isEqualTo(429);
        assertThat(blocked.getResponse().getHeader("Retry-After")).isEqualTo("900");
        assertThat(body(blocked)).contains("\"success\":false").contains("TOO_MANY_ATTEMPTS");
    }

    @Test
    @DisplayName("I-03: giới hạn tính theo từng tài khoản, tài khoản khác không bị ảnh hưởng")
    void limitIsPerUsername() throws Exception {
        String victim = "{\"username\":\"victim-" + uid() + "@test.local\",\"password\":\"x\"}";
        for (int i = 0; i < 11; i++) {
            mockMvc.perform(post("/api/auth/web/login").contentType(MediaType.APPLICATION_JSON).content(victim)).andReturn();
        }
        String other = "{\"username\":\"other-" + uid() + "@test.local\",\"password\":\"x\"}";
        MvcResult r = mockMvc.perform(post("/api/auth/web/login").contentType(MediaType.APPLICATION_JSON).content(other)).andReturn();
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("I-07: không thể có hai dòng điểm danh cho cùng học viên và buổi học")
    void attendanceIsUniquePerStudentAndSession() {
        Partner root = rootCenter("I07");
        ClassEntity clazz = classOf(root);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        ClassSchedule schedule = scheduleOf(clazz, null, root.getId());

        attendanceRepository.saveAndFlush(Attendance.builder().classScheduleId(schedule.getId())
                .studentId(student.getId()).partnerId(root.getId()).status(AttendanceStatus.PRESENT).build());

        assertThatThrownBy(() -> attendanceRepository.saveAndFlush(Attendance.builder().classScheduleId(schedule.getId())
                .studentId(student.getId()).partnerId(root.getId()).status(AttendanceStatus.LATE).build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("I-14: migration V158 che token đã lỡ lưu trong audit_logs, giữ nguyên tham số thường")
    void scrubMigrationRedactsStoredSecrets() throws Exception {
        String marker = "scrub-" + uid();
        AuditLog leaked = auditLogRepository.save(AuditLog.builder().httpMethod("GET")
                .path("/api/auth/confirm-reset-password").queryString("token=SECRET-" + marker)
                .statusCode(200).build());
        AuditLog paypal = auditLogRepository.save(AuditLog.builder().httpMethod("GET")
                .path("/api/payments/paypal/return").queryString("token=EC-" + marker + "&PayerID=ABC&page=2")
                .statusCode(200).build());
        AuditLog ordinary = auditLogRepository.save(AuditLog.builder().httpMethod("GET")
                .path("/api/partner/students").queryString("keyword=" + marker + "&page=1")
                .statusCode(200).build());

        jdbc.execute("ALTER TABLE audit_logs DISABLE TRIGGER USER");
        try {
            jdbc.execute((java.sql.Connection con) -> {
                ScriptUtils.executeSqlScript(con, new ClassPathResource("db/migration/V158__audit_logs_scrub_secrets.sql"));
                return null;
            });
        } finally {
            jdbc.execute("ALTER TABLE audit_logs ENABLE TRIGGER USER");
        }

        assertThat(auditLogRepository.findById(leaked.getId()).orElseThrow().getQueryString()).isEqualTo("token=[REDACTED]");
        assertThat(auditLogRepository.findById(paypal.getId()).orElseThrow().getQueryString())
                .isEqualTo("token=[REDACTED]&PayerID=[REDACTED]&page=2");
        assertThat(auditLogRepository.findById(ordinary.getId()).orElseThrow().getQueryString())
                .isEqualTo("keyword=" + marker + "&page=1");
    }
}
