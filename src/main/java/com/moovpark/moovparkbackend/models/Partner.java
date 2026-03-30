package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Đối tác (Partner) — trung tâm/cơ sở giáo dục được cấp phép hoạt động trên nền tảng MoovPark.
 * Partner là pivot entity: gần như mọi entity khác đều tham chiếu đến Partner để đảm bảo data isolation.
 */
@Entity
@Table(name = "partners")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Partner {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // WHY: UserId là String vì User dùng UUID (Spring Security / Identity)
    @Column(name = "user_id")
    private String userId;

    @Column(name = "country_id")
    private Integer countryId;

    @Column(name = "center_name")
    private String centerName;

    private String address;
    private String phone;
    private String email;
    private String avt;

    @Column(name = "cover_avt")
    private String coverAvt;

    @Column(columnDefinition = "TEXT")
    private String introduction;

    // WHY: Dùng @Enumerated(STRING) thay vì ORDINAL để DB-readable và an toàn khi thêm enum value
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private PartnerStatus status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    private String image;

    @Column(name = "is_trial")
    @Builder.Default
    private boolean isTrial = false;

    @Column(name = "trial_start_date")
    private LocalDateTime trialStartDate;

    @Column(name = "trial_end_date")
    private LocalDateTime trialEndDate;

    @Column(name = "plan_name")
    @Builder.Default
    private String planName = "";

    @Column(name = "is_center")
    private Boolean isCenter;

    public Boolean getIsCenter() {
        return isCenter;
    }

    public Integer getCenterId() {
        return center != null ? center.getId() : null;
    }

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "center_id")
    private Center center;

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Teacher> teachers = new ArrayList<>();

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Parent> parents = new ArrayList<>();

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ClassEntity> classes = new ArrayList<>();

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Course> courses = new ArrayList<>();

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReportTemplate> reportTemplates = new ArrayList<>();

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<TeacherInvitation> invitations = new ArrayList<>();
}
