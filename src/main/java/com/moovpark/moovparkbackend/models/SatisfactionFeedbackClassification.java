package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.SatisfactionSentiment;
import com.moovpark.moovparkbackend.models.enums.SatisfactionSourceType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "satisfaction_feedback_classifications", uniqueConstraints = @UniqueConstraint(
        name = "uq_satisfaction_source", columnNames = {"source_type", "source_id"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class SatisfactionFeedbackClassification extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "branch_id")
    private Integer branchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 24)
    private SatisfactionSourceType sourceType;

    @Column(name = "source_id", nullable = false, length = 120)
    private String sourceId;

    private Integer rating;

    @Column(name = "target_type", length = 16)
    private String targetType;

    @Column(name = "target_id")
    private Integer targetId;

    @Column(name = "feedback_at", nullable = false)
    private LocalDateTime feedbackAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<String> topics = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private SatisfactionSentiment sentiment;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(nullable = false, length = 16)
    @Builder.Default
    private String status = "GENERATING";

    @Column(name = "alerted_at")
    private LocalDateTime alertedAt;

    @Column(length = 120)
    private String model;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;
}
