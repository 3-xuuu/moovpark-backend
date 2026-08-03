package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Tin tuyển dụng ứng viên đánh dấu để xem lại. Xem
 * V20260803_06__create_saved_jobs.sql cho lý do tách khỏi job_applications.
 */
@Entity
@Table(name = "saved_jobs", uniqueConstraints = @UniqueConstraint(
        name = "UC_SavedJob_Profile_JobPost",
        columnNames = {"talent_profile_id", "job_post_id"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class SavedJob extends BaseEntity {

    @Column(name = "talent_profile_id", nullable = false)
    private Integer talentProfileId;

    @Column(name = "job_post_id", nullable = false)
    private Integer jobPostId;
}
