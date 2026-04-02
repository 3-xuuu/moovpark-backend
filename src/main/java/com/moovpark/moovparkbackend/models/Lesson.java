package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Lesson — Bài học thuộc Course.
 * WHY: Attachments dùng polymorphic Attachment (AttachableType.LESSON).
 */
@Entity
@Table(name = "lessons")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Lesson extends BaseEntity {

    @Column(name = "course_id", nullable = false)
    private int courseId;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    // --- Relationship ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", insertable = false, updatable = false)
    private Course course;
}
