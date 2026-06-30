package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Entity
@Table(name = "assignment_submissions")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AssignmentSubmission extends BaseEntity {

    @Column(name = "assignment_id", nullable = false)
    private int assignmentId;

    @Column(name = "student_id", nullable = false)
    private int studentId;

    @Column(name = "parent_id")
    private Integer parentId;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "text_answer", columnDefinition = "TEXT")
    private String textAnswer;

    /** Grade chuoi cho mem (vd "A", "A-", "85") — nullable cho submission chua cham. */
    @Column(name = "grade", length = 8)
    private String grade;

    /** Nhan xet cua giao vien khi cham (kem grade) — free-text, nullable. */
    @Column(name = "feedback", columnDefinition = "TEXT")
    private String feedback;

    /**
     * Flag tre. Set khi insert/update submission boi service (so sanh
     * {@code submittedAt} vs {@code assignment.dueAt}). KHONG derive luc read
     * de tranh JOIN N+1.
     */
    @Column(name = "is_late", nullable = false)
    private boolean isLate;

    @Column(name = "graded_at")
    private LocalDateTime gradedAt;

    /** User id cua nguoi cham (teacher); FK SET NULL khi user bi xoa. */
    @Column(name = "graded_by")
    private Integer gradedBy;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignment_id", insertable = false, updatable = false)
    private Assignment assignment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;
}
