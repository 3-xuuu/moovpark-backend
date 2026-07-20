package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Mốc Gantt 2026–2030 nhánh MoovPark Center Licensing (mục 8, kế hoạch portal). */
@Entity
@Table(name = "investment_timeline_milestones")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestmentTimelineMilestone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investment_id", nullable = false)
    private Integer investmentId;

    @Column(name = "milestone_key", nullable = false, length = 32)
    private String milestoneKey;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "planned_start")
    private LocalDate plannedStart;

    @Column(name = "planned_end")
    private LocalDate plannedEnd;

    @Column(length = 16, nullable = false)
    @Builder.Default
    private String status = "PENDING"; // PENDING | IN_PROGRESS | DONE

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
