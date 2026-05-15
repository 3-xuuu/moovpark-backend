package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.Gender;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Student — Học sinh thuộc 1 Partner, có thể được gắn với Parent.
 */
@Entity
@Table(name = "students")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Student extends BaseEntity {

    @Column(name = "parent_id")
    private Integer parentId;

    /**
     * Root tenant cua student = id cua Complex/Center cha.
     *
     * WHY pool student o root thay vi gan moi zone?
     * -> Student la cross-zone: 1 HS enroll Class o zone A + Class o zone B
     *    -> tu dong cross-zone qua bang StudentClass.
     * -> Zone xem "students cua minh" = JOIN qua StudentClass + ClassEntity.partnerId
     *    (= zoneId). Root xem "all students" = WHERE root_tenant_id = currentRoot.
     */
    /**
     * NULL = legacy student chua duoc gan rootTenant (sau migration V20260514).
     * Service tao moi PHAI set rootTenantId; query list pool phai filter IS NOT NULL.
     */
    @Column(name = "root_tenant_id")
    private Integer rootTenantId;

    @Column(name = "full_name", columnDefinition = "NVARCHAR(255)")
    private String fullName;

    @Enumerated(EnumType.ORDINAL)
    @Column(name = "gt")
    @Builder.Default
    private Gender gender = Gender.MALE;

    /** Căn cước công dân */
    private String cccd;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Nationalized
    private String status;

    /** JSON mô tả mở rộng */
    @Column(name = "description_json", columnDefinition = "NVARCHAR(MAX)")
    private String descriptionJson;

    // --- Relationships ---

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "root_tenant_id", insertable = false, updatable = false)
    private Partner rootTenant;

    @JsonIgnore
    @OneToMany(mappedBy = "student", fetch = FetchType.LAZY)
    @Builder.Default
    private List<StudentClass> studentClasses = new ArrayList<>();
}
