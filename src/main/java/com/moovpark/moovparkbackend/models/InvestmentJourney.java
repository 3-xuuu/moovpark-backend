package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Hành trình tiến độ của nhà đầu tư qua các stage. */
@Entity
@Table(name = "investment_journeys")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestmentJourney {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "investment_id", nullable = false)
    private Integer investmentId;

    @Column(name = "current_stage", nullable = false)
    private int currentStage; // 1–5

    @Column(name = "stage_updated_at")
    private LocalDateTime stageUpdatedAt;

    @Column(name = "is_completed")
    @Builder.Default
    private boolean isCompleted = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "investment_id", insertable = false, updatable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Investment investment;

    @OneToMany(mappedBy = "investmentJourney", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<InvestmentStageLog> stageLogs = new ArrayList<>();
}
