package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "teacher_coaching_snapshots", uniqueConstraints = @UniqueConstraint(
        name = "uq_teacher_coaching_month", columnNames = {"root_tenant_id", "teacher_id", "coaching_month"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TeacherCoachingSnapshot extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "teacher_id", nullable = false)
    private Integer teacherId;

    @Column(name = "coaching_month", nullable = false)
    private LocalDate coachingMonth;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metrics_snapshot", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> metricsSnapshot = Map.of();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "evidence_snapshot", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<Map<String, Object>> evidenceSnapshot = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "strengths", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<Map<String, Object>> strengths = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "improvements", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<Map<String, Object>> improvements = new ArrayList<>();

    @Column(name = "tone_note", columnDefinition = "TEXT")
    private String toneNote;

    private String model;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;
}
