package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Staged AI output; {@code report_template_sections.skill_key} remains authoritative. */
@Entity
@Table(name = "report_template_skill_suggestions")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ReportTemplateSkillSuggestion extends BaseEntity {

    @Column(name = "template_id", nullable = false)
    private Integer templateId;

    @Column(name = "section_id", nullable = false)
    private Integer sectionId;

    @Column(name = "suggested_skill_key", length = 64)
    private String suggestedSkillKey;

    @Column(nullable = false, precision = 4, scale = 3)
    private BigDecimal confidence;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(length = 120)
    private String model;

    @Column(name = "reviewed_by")
    private Integer reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;
}
