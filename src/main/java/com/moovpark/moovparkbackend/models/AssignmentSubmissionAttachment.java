package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

/** File đính kèm của AssignmentSubmission. */
@Entity
@Table(name = "assignment_submission_attachments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignmentSubmissionAttachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "assignment_submission_id", nullable = false)
    private Integer assignmentSubmissionId;

    @Column(name = "file_url", nullable = false)
    private String fileUrl;

    @Column(name = "file_type")
    private String fileType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignment_submission_id", insertable = false, updatable = false)
    private AssignmentSubmission assignmentSubmission;
}
