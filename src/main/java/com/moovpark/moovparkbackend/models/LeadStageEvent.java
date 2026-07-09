package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.LeadStage;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Bản ghi mỗi lần lead chuyển stage — nguồn tính reaction-time (NEW→CONTACTED)
 * và funnel cho KPI. Append-only; xoá theo lead (ON DELETE CASCADE).
 */
@Entity
@Table(name = "lead_stage_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeadStageEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "lead_id", nullable = false)
    private Integer leadId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_stage", length = 30)
    private LeadStage fromStage;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_stage", nullable = false, length = 30)
    private LeadStage toStage;

    /** Staff thực hiện chuyển (NULL cho sự kiện public/system). */
    @Column(name = "actor_staff_id")
    private Integer actorStaffId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
