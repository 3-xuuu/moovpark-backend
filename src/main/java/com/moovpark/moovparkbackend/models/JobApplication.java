package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * JobApplication — 1 ứng viên (TalentProfile) ứng tuyển 1 JobPost.
 * UNIQUE(job_post_id, talent_profile_id) — chặn apply trùng ở tầng DB.
 *
 * WHY moveTo() rich-domain (mirror TeacherRequest.approve()/reject()): tránh
 * di chuyển kanban stage sau khi đã HIRED/REJECTED (terminal) — guard nằm ở
 * entity, không rải rác trong service.
 */
@Entity
@Table(name = "job_applications", uniqueConstraints = @UniqueConstraint(
        name = "UC_JobApplication_JobPost_TalentProfile",
        columnNames = {"job_post_id", "talent_profile_id"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class JobApplication extends BaseEntity {

    @Column(name = "job_post_id", nullable = false)
    private Integer jobPostId;

    @Column(name = "talent_profile_id", nullable = false)
    private Integer talentProfileId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ApplicationStage stage = ApplicationStage.NEW;

    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String note;

    private Integer rating;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    /** NULL = chưa từng mở card này lần nào — kanban dùng để tô nổi hồ sơ chưa xem. */
    @Column(name = "viewed_at")
    private LocalDateTime viewedAt;

    /**
     * Ứng viên đã là giáo viên / nhân viên của trung tâm TẠI LÚC ỨNG TUYỂN (chụp ở apply). Hire đọc cột này thay vì tính lại,
     * để trung tâm không né phí Talent bằng cách tạo trước một giáo viên trùng email sau khi thấy hồ sơ. NULL = hồ sơ cũ trước
     * cột này (V165), khi đó tính lại như trước.
     */
    @Column(name = "existing_member")
    private Boolean existingMember;

    // ──────────────────────── Domain Behavior ────────────────────────

    public void moveTo(ApplicationStage newStage) {
        guardNotTerminal();
        this.stage = newStage;
        if (newStage.isTerminal()) {
            this.respondedAt = LocalDateTime.now();
        }
    }

    private void guardNotTerminal() {
        if (this.stage.isTerminal()) {
            throw new BusinessException(
                    "Cannot move application: already in terminal stage '%s'.".formatted(this.stage));
        }
    }
}
