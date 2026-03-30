package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Giáo viên (Teacher) — nhân sự giảng dạy liên kết với một Partner.
 * Teacher có thể được mời (TeacherInvitation) từ nhiều Partner khác nhau.
 */
@Entity
@Table(name = "teachers")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Teacher {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "partner_id")
    private Integer partnerId;

    private String degree;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    @Column(name = "full_name")
    private String fullName;

    private String email;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    private String gender;

    @Column(name = "phone_number")
    private String phoneNumber;

    private String address;
    private String avatar;

    @Column(name = "preferred_contact")
    private String preferredContact;

    @Column(name = "area_of_expertise")
    private String areaOfExpertise;

    @Column(name = "years_of_experience")
    private String yearsOfExperience;

    @Column(name = "portfolio_url")
    private String portfolioUrl;

    @Column(name = "tell_us", columnDefinition = "TEXT")
    private String tellUs;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    // WHY: CascadeType.ALL để khi xóa Teacher thì Certificate và Invitation bị xóa theo
    @OneToMany(mappedBy = "teacher", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<Certificate> certificates = new ArrayList<>();

    @OneToMany(mappedBy = "teacher", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<TeacherInvitation> invitations = new ArrayList<>();
}
