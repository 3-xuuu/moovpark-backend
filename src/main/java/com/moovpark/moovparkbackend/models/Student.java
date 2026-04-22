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

    @Column(name = "partner_id")
    private Integer partnerId;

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
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @JsonIgnore
    @OneToMany(mappedBy = "student", fetch = FetchType.LAZY)
    @Builder.Default
    private List<StudentClass> studentClasses = new ArrayList<>();
}
