package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassScheduleLesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * Repository cho bảng trung gian {@link ClassScheduleLesson} (M:N Schedule ↔ Lesson).
 *
 * <p><b>WHY tách repository riêng thay vì cascade qua {@code ClassSchedule}:</b>
 * Quan hệ {@code @OneToMany scheduleLessons} trên {@link com.moovpark.moovparkbackend.models.ClassSchedule}
 * đang để {@code insertable=false/updatable=false} (read-only mapping, không có cascade).
 * Persist junction qua cascade sẽ buộc phải mở cascade + đổi ownership của association,
 * rủi ro side-effect lên các read-path đã tối ưu (mapBatch). Dùng repository riêng để
 * ghi junction một cách tường minh, cô lập write-path khỏi read-path.</p>
 *
 * <p>Khóa chính là composite {@link ClassScheduleLesson.ClassScheduleLessonId}.</p>
 */
@Repository
public interface ClassScheduleLessonRepository
        extends JpaRepository<ClassScheduleLesson, ClassScheduleLesson.ClassScheduleLessonId> {

    /**
     * Xoá toàn bộ junction của 1 buổi học — dùng cho flow "replace lessons" khi update.
     *
     * <p><b>WHY bulk @Query thay vì derived deleteBy:</b> {@code classScheduleId} là 1
     * phần của {@code @IdClass}; bulk JPQL delete tường minh tránh mọi mơ hồ khi Spring
     * Data suy ra query từ tên method trên composite key, đồng thời chạy 1 câu DELETE
     * duy nhất (không load entity rồi xoá từng cái).</p>
     */
    List<ClassScheduleLesson> findByClassScheduleId(int classScheduleId);

    @Modifying
    @Query("DELETE FROM ClassScheduleLesson csl WHERE csl.classScheduleId = :scheduleId")
    void deleteByScheduleId(@Param("scheduleId") int scheduleId);

    /**
     * Tên bài học lớp đã học trong khoảng ngày — cho nháp AI (plan AI_SERVICE §7) grounding
     * `next_steps` vào chủ đề THẬT thay vì gợi ý chung chung ("đăng ký khoá tiếp theo").
     */
    @Query("""
            SELECT DISTINCT l.title FROM ClassScheduleLesson csl
            JOIN csl.classSchedule cs
            JOIN csl.lesson l
            WHERE cs.classId = :classId
              AND cs.date >= :from
              AND cs.date <= :to
            ORDER BY l.title
            """)
    List<String> findLessonTitlesByClassIdAndDateRange(
            @Param("classId") Integer classId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}
