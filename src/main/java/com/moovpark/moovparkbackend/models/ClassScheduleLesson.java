package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;

/**
 * ClassScheduleLesson — Bảng trung gian M:N giữa ClassSchedule và Lesson.
 */
@Entity
@Table(name = "class_schedule_lessons")
@IdClass(ClassScheduleLesson.ClassScheduleLessonId.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassScheduleLesson {

    @Id
    @Column(name = "class_schedule_id")
    private int classScheduleId;

    @Id
    @Column(name = "lesson_id")
    private int lessonId;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_schedule_id", insertable = false, updatable = false)
    private ClassSchedule classSchedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id", insertable = false, updatable = false)
    private Lesson lesson;

    // --- Composite Key class ---

    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClassScheduleLessonId implements Serializable {
        private int classScheduleId;
        private int lessonId;
    }
}
