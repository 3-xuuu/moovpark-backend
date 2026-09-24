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
 * Teacher â€” GiÃ¡o viÃªn thuá»™c 1 Partner.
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

    /**
     * Root tenant cua teacher = id cua Complex/Center cha.
     *
     * WHY denormalize thay vi join partner.parent_id moi lan?
     * -> Query "list teacher pool cua complex" la hot path (admin xem
     *    /admin/teachers, zone xem /admin/teacher-assignments). Denormalize
     *    cho O(1) scan + index, khong can join partner table.
     *
     * INVARIANT: 1 teacher = 1 rootTenantId (user da xac nhan: "1 teacher
     * chi day duoc o 1 complex"). Doi root tuong duong tao teacher moi.
     *
     * Zone(s) teacher dang day -> xem qua teacher_zone_assignments (junction).
     */
    /**
     * NULL = pending public application (chua duoc admin nao duyet).
     * Service list pool phai filter "rootTenantId IS NOT NULL".
     */
    @Column(name = "root_tenant_id")
    private Integer rootTenantId;

    @Nationalized
    private String degree;

    @Column(name = "degree_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> degreeI18n;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    @Column(name = "show_on_web")
    @Builder.Default
    private boolean showOnWeb = false;

    @Column(name = "full_name", columnDefinition = "VARCHAR(255)")
    private String fullName;

    /**
     * Mã hoá at rest. findByEmail + search đi qua {@link #emailHash} (exact-match,
     * lowercase), xem {@link com.moovpark.moovparkbackend.utils.IdentityBlindIndex}.
     */
    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    /** HMAC-SHA256(lowercase email) — NULL = row cũ chưa backfill. */
    @Column(name = "email_hash", length = 64)
    private String emailHash;

    @PrePersist
    @PreUpdate
    void syncEmailIndex() {
        var index = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (index == null) return; // context chưa lên — backfill runner sẽ vá.
        this.emailHash = index.hash(email);
    }

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Nationalized
    private String gender;

    /** Mã hoá at rest (AES-256-GCM) — không dùng cho tra cứu/search ở đâu. */
    @Column(columnDefinition = "TEXT", name = "phone_number")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phoneNumber;

    @Column(columnDefinition = "TEXT")
    @Nationalized
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String address;
    private String avatar;

    @Column(name = "preferred_contact")
    private String preferredContact;

    @Nationalized
    @Column(name = "area_of_expertise")
    private String areaOfExpertise;

    @Column(name = "area_of_expertise_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> areaOfExpertiseI18n;

    /**
     * Chức danh (khối/nghề, vd "Giáo viên", "PT", "HLV bộ môn") — lọc
     * /admin/teachers theo taxonomy. NULL = chưa gán (data cũ). Xem
     * V20260804_01__create_job_categories.sql.
     */
    @Column(name = "job_category_id")
    private Integer jobCategoryId;

    @Nationalized
    @Column(name = "years_of_experience")
    private String yearsOfExperience;

    @Column(name = "years_of_experience_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> yearsOfExperienceI18n;

    @Column(name = "portfolio_url")
    private String portfolioUrl;

    @Column(name = "tell_us", columnDefinition = "TEXT")
    private String tellUs;

    // --- Relationships ---

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "root_tenant_id", insertable = false, updatable = false)
    private Partner rootTenant;

    @JsonIgnore
    @OneToMany(mappedBy = "teacher", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Certificate> certificates = new ArrayList<>();

    /**
     * Zones ma teacher dang duoc phan cong day.
     *
     * WHY ManyToMany qua junction entity (khong dung @ManyToMany thuan)?
     * -> Can metadata: status (ACTIVE/INACTIVE), assignedAt, assignedBy.
     * -> @ManyToMany thuan chi cho phep junction "thin" (2 FK), khong them field.
     */
    @JsonIgnore
    @OneToMany(mappedBy = "teacher", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<TeacherZoneAssignment> zoneAssignments = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "teacher", fetch = FetchType.LAZY)
    @Builder.Default
    private List<TeacherRequest> requests = new ArrayList<>();
}
