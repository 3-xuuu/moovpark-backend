package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Teacher — Giáo viên thuộc 1 Partner.
 */
@Entity
@Table(name = "teachers")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Teacher extends BaseEntity {

    @Column(name = "user_id")
    private Integer userId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Nationalized
    private String degree;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    @Column(name = "show_on_web")
    @Builder.Default
    private boolean showOnWeb = false;

    @Column(name = "full_name", columnDefinition = "NVARCHAR(255)")
    private String fullName;

    private String email;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Nationalized
    private String gender;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Nationalized
    private String address;
    private String avatar;

    @Column(name = "preferred_contact")
    private String preferredContact;

    @Nationalized
    @Column(name = "area_of_expertise")
    private String areaOfExpertise;

    @Nationalized
    @Column(name = "years_of_experience")
    private String yearsOfExperience;

    @Column(name = "portfolio_url")
    private String portfolioUrl;

    @Column(name = "tell_us", columnDefinition = "NVARCHAR(MAX)")
    private String tellUs;

    // --- Relationships ---

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @JsonIgnore
    @OneToMany(mappedBy = "teacher", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Certificate> certificates = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "teacher", fetch = FetchType.LAZY)
    @Builder.Default
    private List<TeacherRequest> requests = new ArrayList<>();
}
