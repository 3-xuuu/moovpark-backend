package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TalentHomeSlotStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/** Suất "Lên trang chủ" của một tin (V216, docs/TALENT_HOT_JOBS_REVIEW.md D1). */
@Entity
@Table(name = "talent_home_slots")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentHomeSlot extends BaseEntity {

    @Column(name = "job_post_id", nullable = false)
    private Integer jobPostId;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private TalentHomeSlotStatus status;

    /** Giờ vào hàng; thứ tự cấp suất theo cột này. */
    @Column(name = "queued_at", nullable = false)
    private LocalDateTime queuedAt;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    @Column(name = "ends_at")
    private LocalDateTime endsAt;
}
