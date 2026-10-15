package com.moovpark.moovparkbackend.services;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Tỉ lệ bài tập đã nộp của một học viên trong một lớp — nguồn dữ liệu hệ thống cho mục {@code AUTO} của khung đánh giá
 * ({@code homework.submitted_pct}), trường tuỳ biến tự động và điều kiện của cam kết đầu ra.
 */
@Service
@RequiredArgsConstructor
public class HomeworkStatsService {

    private final EntityManager entityManager;

    /**
     * % bài tập đã nộp (mỗi bài tính một lần dù nộp lại) trên số bài đã giao cho lớp; null khi lớp chưa giao bài nào trong khoảng.
     *
     * @param from giao từ ngày này (tính cả); null = không giới hạn đầu
     * @param to   giao tới ngày này (tính cả); null = không giới hạn cuối
     */
    @Transactional(readOnly = true)
    public BigDecimal submittedPct(Integer classId, Integer studentId, LocalDate from, LocalDate to) {
        java.sql.Timestamp start = from == null ? java.sql.Timestamp.valueOf("1970-01-01 00:00:00")
                : java.sql.Timestamp.valueOf(from.atStartOfDay());
        java.sql.Timestamp end = to == null ? java.sql.Timestamp.valueOf("2999-12-31 23:59:59")
                : java.sql.Timestamp.valueOf(to.plusDays(1).atStartOfDay());
        Number total = (Number) entityManager.createNativeQuery("""
                SELECT COUNT(DISTINCT a.id) FROM assignments a JOIN class_schedules cs ON cs.id = a.class_schedule_id
                WHERE cs.class_id = :classId AND COALESCE(a.assigned_at, a.created_at) >= :start AND COALESCE(a.assigned_at, a.created_at) < :end
                """).setParameter("classId", classId).setParameter("start", start).setParameter("end", end).getSingleResult();
        if (total.longValue() == 0) return null;
        Number done = (Number) entityManager.createNativeQuery("""
                SELECT COUNT(DISTINCT s.assignment_id) FROM assignment_submissions s
                JOIN assignments a ON a.id = s.assignment_id JOIN class_schedules cs ON cs.id = a.class_schedule_id
                WHERE cs.class_id = :classId AND s.student_id = :studentId AND s.submitted_at IS NOT NULL
                  AND COALESCE(a.assigned_at, a.created_at) >= :start AND COALESCE(a.assigned_at, a.created_at) < :end
                """).setParameter("classId", classId).setParameter("studentId", studentId)
                .setParameter("start", start).setParameter("end", end).getSingleResult();
        return BigDecimal.valueOf(done.longValue() * 100L).divide(BigDecimal.valueOf(total.longValue()), 2, RoundingMode.HALF_UP);
    }
}
