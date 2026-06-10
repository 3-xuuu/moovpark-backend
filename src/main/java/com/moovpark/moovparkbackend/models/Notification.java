package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

/**
 * Notification â€” ThÃ´ng bÃ¡o há»‡ thá»‘ng gá»­i Ä‘áº¿n Teacher hoáº·c Parent qua OneSignal.
 */
@Entity
@Table(name = "notifications")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Notification extends BaseEntity {

    @Column(name = "partner_id")
    private Integer partnerId;

    @Nationalized
    private String title;

    @Column(columnDefinition = "TEXT")
    private String message;

    private String url;

    private String type;

    /** Optional: target a specific course (null = all courses) */
    @Column(name = "course_id")
    private Integer courseId;

    /** Optional: target a specific class within the course (null = all classes) */
    @Column(name = "class_id")
    private Integer classId;

    /**
     * Branch delegation (P7): zone gửi → branch_id = zoneId; root gửi → null.
     * partner_id LUÔN = root_tenant_id (audience/topic key theo root). branch_id
     * chỉ để CÔ LẬP danh sách phía quản trị (zone chỉ thấy notif của mình).
     */
    @Column(name = "branch_id")
    private Integer branchId;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", insertable = false, updatable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;
}
