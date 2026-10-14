package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.RenewalOutcomeType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Kết quả tái tục của một học viên ở một lớp (V66). Mỗi (học viên, lớp cũ) tối đa một dòng. */
@Entity
@Table(name = "renewal_outcomes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RenewalOutcome {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "from_class_id", nullable = false)
    private Integer fromClassId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RenewalOutcomeType outcome;

    @Column(length = 500)
    private String reason;

    @Column(name = "assignee_user_id")
    private Integer assigneeUserId;

    @Column(name = "updated_by_user_id")
    private Integer updatedByUserId;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}
