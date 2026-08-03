package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.InterviewStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Một buổi phỏng vấn video (HybeLive) cho 1 hồ sơ ứng tuyển.
 * Xem V20260803_04__create_job_interviews.sql cho lý do tách bảng.
 */
@Entity
@Table(name = "job_interviews")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class JobInterview extends BaseEntity {

    @Column(name = "job_application_id", nullable = false)
    private Integer jobApplicationId;

    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;

    @Column(name = "duration_minutes", nullable = false)
    @Builder.Default
    private Integer durationMinutes = 30;

    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String note;

    /* ====== PHÒNG HYBELIVE — chỉ có giá trị từ lúc người phỏng vấn mở phòng ====== */
    @Column(name = "hybelive_code", length = 64)
    private String hybeliveCode;

    @Column(name = "hybelive_deep_link", length = 255)
    private String hybeliveDeepLink;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private InterviewStatus status = InterviewStatus.SCHEDULED;
}
