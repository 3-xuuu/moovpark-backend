package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassScheduleLesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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
}
