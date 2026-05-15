package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.moovpark.moovparkbackend.models.enums.AssignmentStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * TeacherZoneAssignment — junction entity giua Teacher (pool tai root) va Zone
 * (partner leaf trong complex/center).
 *
 * WHY junction co metadata thay vi @ManyToMany thuan?
 * -> Can theo doi status (ACTIVE/INACTIVE de tam ngung khong xoa), assignedAt
 *    (audit), assignedBy (ai phan cong). @ManyToMany thuan chi cho phep
 *    junction "thin" (2 FK), khong them duoc field.
 *
 * INVARIANTS:
 * - teacher.rootTenantId == zone.parentId  (zone phai cung complex/center voi teacher)
 *   -> Service layer phai validate truoc khi insert. Khong constraint o DB vi
 *      can join 2 bang phuc tap.
 * - UNIQUE(teacher_id, zone_id) o DB de tranh duplicate.
 */
@Entity
@Table(
        name = "teacher_zone_assignments",
        uniqueConstraints = @UniqueConstraint(
                name = "UQ_tza_teacher_zone",
                columnNames = {"teacher_id", "zone_id"}
        )
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TeacherZoneAssignment extends BaseEntity {

    @Column(name = "teacher_id", nullable = false)
    private Integer teacherId;

    /** Zone = partner leaf (PartnerType=PARTNER, parent type=COMPLEX/CENTER). */
    @Column(name = "zone_id", nullable = false)
    private Integer zoneId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private AssignmentStatus status = AssignmentStatus.ACTIVE;

    @Column(name = "assigned_at", nullable = false)
    @Builder.Default
    private LocalDateTime assignedAt = LocalDateTime.now();

    /** User.id cua admin (root) thuc hien phan cong — null neu la backfill. */
    @Column(name = "assigned_by")
    private Integer assignedBy;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "zone_id", insertable = false, updatable = false)
    private Partner zone;
}
