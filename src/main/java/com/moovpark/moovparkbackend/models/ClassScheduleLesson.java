package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;

/**
 * Bảng nối giữa ClassSchedule và Lesson — một buổi học gảng dạy bài học nào.
 * Composite PK = (classScheduleId, lessonId).
 */
@Entity
@Table(name = "class_schedule_lessons")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassScheduleLesson {

    @EmbeddedId
    private ClassScheduleLessonKey id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("classScheduleId")
    @JoinColumn(name = "class_schedule_id")
    private ClassSchedule classSchedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("lessonId")
    @JoinColumn(name = "lesson_id")
    private Lesson lesson;

    @Embeddable
    @Getter
    @Setter
    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClassScheduleLessonKey implements Serializable {
        @Column(name = "class_schedule_id")
        private Integer classScheduleId;

        @Column(name = "lesson_id")
        private Integer lessonId;
    }
}
