package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Durable AI draft plus deterministic evidence snapshot. */
@Entity
@Table(name = "student_growth_profiles")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class StudentGrowthProfile extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "branch_id")
    private Integer branchId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(nullable = false, length = 16)
    @Builder.Default
    private String status = "PENDING";

    @Column(nullable = false, length = 8)
    private String lang;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String overview;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "skill_insights", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<SkillInsight> skillInsights = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "learning_style", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> learningStyle = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<RoadmapStep> roadmap = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "parent_tips", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> parentTips = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "evidence_snapshot", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private Map<String, Object> evidenceSnapshot = new LinkedHashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "skill_trends", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private Map<String, String> skillTrends = new LinkedHashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "candidate_course_ids", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<Integer> candidateCourseIds = new ArrayList<>();

    @Column(length = 120)
    private String model;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;

    @Column(name = "generated_by_user_id", nullable = false)
    private Integer generatedByUserId;

    @Column(name = "approved_by_user_id")
    private Integer approvedByUserId;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SkillInsight {
        private String skill;
        private String direction;
        private String narrative;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoadmapStep {
        private String horizon;
        private String goal;
        private List<String> inClass;
        private List<String> atHome;
        private Integer suggestedCourseId;
    }
}
