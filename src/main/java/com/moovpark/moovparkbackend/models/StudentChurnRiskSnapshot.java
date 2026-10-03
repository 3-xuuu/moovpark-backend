package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Snapshot tuần: điểm/evidence deterministic của D1 và nội dung AI của D2. */
@Entity
@Table(name = "student_churn_risk_snapshots", uniqueConstraints = @UniqueConstraint(
        name = "uq_student_churn_risk_week", columnNames = {"root_tenant_id", "student_id", "assessment_week"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class StudentChurnRiskSnapshot extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "branch_id")
    private Integer branchId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "assessment_week", nullable = false)
    private LocalDate assessmentWeek;

    @Column(name = "assessed_at", nullable = false)
    private LocalDate assessedAt;

    @Column(nullable = false)
    private int score;

    @Column(nullable = false, length = 10)
    private String level;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<SignalEvidence> signals = new ArrayList<>();

    @Column(columnDefinition = "TEXT")
    private String reason;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "evidence_codes", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> evidenceCodes = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> approach = new ArrayList<>();

    @Column(name = "message_draft", columnDefinition = "TEXT")
    private String messageDraft;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private ChurnRiskHandlingStatus status = ChurnRiskHandlingStatus.GENERATING;

    @Column(name = "handling_note", columnDefinition = "TEXT")
    private String handlingNote;

    @Column(name = "handled_by_user_id")
    private Integer handledByUserId;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;

    @Column(name = "contacted_at")
    private LocalDateTime contactedAt;

    @Column(name = "retained_after_60_days")
    private Boolean retainedAfter60Days;

    @Column(name = "outcome_evaluated_at")
    private LocalDateTime outcomeEvaluatedAt;

    @Column(length = 120)
    private String model;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SignalEvidence {
        private String code;
        private int points;
        private double currentValue;
        private Double baselineValue;
        private long occurrences;
        private LocalDate evidenceDate;
    }
}
