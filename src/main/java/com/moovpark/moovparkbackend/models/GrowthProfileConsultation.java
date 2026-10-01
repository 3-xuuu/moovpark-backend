package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Idempotency/audit link between a parent CTA and the CRM lead it created. */
@Entity
@Table(name = "growth_profile_consultations", uniqueConstraints = @UniqueConstraint(
        name = "uq_growth_profile_consultation", columnNames = {"profile_id", "parent_id", "course_id"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class GrowthProfileConsultation extends BaseEntity {

    @Column(name = "profile_id", nullable = false)
    private Integer profileId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "parent_id", nullable = false)
    private Integer parentId;

    @Column(name = "course_id", nullable = false)
    private Integer courseId;

    @Column(name = "lead_id", nullable = false)
    private Integer leadId;
}
