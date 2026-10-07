package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tạo lịch theo tuần nay lọc trùng giờ bằng Java trên tập buổi nạp 1 lần
 * ({@code findConflictCandidates} + {@code ScheduleServiceImpl.overlapsExisting}). Kết quả phải
 * khớp câu SQL cũ {@code existsConflict} cho mọi tổ hợp, kể cả chạm mép giờ, giờ NULL, buổi đã huỷ,
 * GV/lớp null (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.11).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ScheduleConflictEquivalenceIT {

    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired ClassScheduleRepository scheduleRepository;

    private static final LocalDate D = LocalDate.of(2026, 11, 2);

    @Test
    @DisplayName("Lọc Java trên tập nạp sẵn = existsConflict SQL cho mọi tổ hợp")
    void javaOverlap_matchesSqlExistsConflict() {
        jdbc.execute("SET LOCAL session_replication_role = replica");
        insert(1, 10, D, "09:00", "10:00", "SCHEDULED");
        insert(2, 20, D, "13:00", "14:30", "SCHEDULED");
        insert(1, 30, D.plusDays(1), "09:00", "10:00", "SCHEDULED");
        insert(3, 10, D, "15:00", "16:00", "CANCELLED");
        insert(null, 40, D, "08:00", "18:00", "SCHEDULED");
        insert(4, 50, D, null, null, "SCHEDULED");
        em.flush();
        em.clear();

        Integer[] teachers = {1, 2, 3, 4, 9, null};
        Integer[] classes = {10, 20, 30, 40, 50, 99, null};
        LocalDate[] dates = {D, D.plusDays(1), D.plusDays(2)};
        String[][] slots = {{"08:00", "09:00"}, {"08:30", "09:30"}, {"09:00", "10:00"}, {"10:00", "11:00"},
                {"09:30", "09:45"}, {"12:00", "13:30"}, {"14:30", "15:00"}, {"15:00", "16:00"}};

        int checked = 0;
        for (Integer t : teachers) {
            for (Integer c : classes) {
                var candidates = scheduleRepository.findConflictCandidates(t, c, D, D.plusDays(2), ScheduleStatus.SCHEDULED);
                for (LocalDate d : dates) {
                    for (String[] slot : slots) {
                        LocalTime start = LocalTime.parse(slot[0]);
                        LocalTime end = LocalTime.parse(slot[1]);
                        boolean sql = scheduleRepository.existsConflict(t, c, d, start, end, ScheduleStatus.SCHEDULED);
                        boolean java = ScheduleServiceImpl.overlapsExisting(candidates, d, start, end);
                        assertThat(java).as("teacher=%s class=%s %s %s-%s", t, c, d, start, end).isEqualTo(sql);
                        checked++;
                    }
                }
            }
        }
        assertThat(checked).isEqualTo(teachers.length * classes.length * dates.length * slots.length);
    }

    private void insert(Integer teacherId, Integer classId, LocalDate date, String start, String end, String status) {
        jdbc.update("""
                INSERT INTO class_schedules (teacher_id, class_id, partner_id, date, start_time, end_time, status)
                VALUES (?, ?, 1, ?, CAST(? AS time), CAST(? AS time), ?)
                """, teacherId, classId, date, start, end, status);
    }
}
