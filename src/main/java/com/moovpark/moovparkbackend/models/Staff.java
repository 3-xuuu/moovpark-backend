package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.StaffRole;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

/**
 * Staff — Nhân viên thuộc Partner (gộp Reception, Academic, Sales, Gate Scanner).
 */
@Entity
@Table(name = "staffs",
       uniqueConstraints = @UniqueConstraint(
               name = "UC_Staff_User_Partner",
               columnNames = {"user_id", "partner_id"}
       ))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Staff extends BaseEntity {

    /** NULL = nhân sự không tài khoản (category.needsSystemAccount=false — Bảo mẫu/IT Support/Thủ kho/Tạp vụ/Bảo trì). */
    @Column(name = "user_id")
    private Integer userId;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** NULL khi userId NULL — nhân sự không tài khoản thì không có quyền hệ thống nào để gán. */
    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 20)
    private StaffRole role;

    @Nationalized
    @Column(length = 100)
    private String position;

    /**
     * Chức danh thực tế (khối/nghề) — TRỤC KHÁC với `role` (quyền hệ thống).
     * NULL = chưa gán (data cũ trước migration taxonomy, hoặc staff tạo mà
     * admin bỏ trống). Xem V20260804_01__create_job_categories.sql.
     */
    @Column(name = "job_category_id")
    private Integer jobCategoryId;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = false;

    /** Fallback identity khi userId NULL (không tài khoản) — User vẫn là SSoT khi có. */
    @Nationalized
    @Column(name = "full_name", length = 150)
    private String fullNameFallback;

    @Column(columnDefinition = "TEXT", name = "email")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String emailFallback;

    @Column(columnDefinition = "TEXT", name = "phone")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phoneFallback;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    // --- Domain helpers ---

    /** User là Single Source of Truth khi có tài khoản; không thì đọc fallback trên chính Staff. */
    public String getFullName() {
        return user != null ? user.getFullName() : fullNameFallback;
    }

    public String getEmail() {
        return user != null ? user.getEmail() : emailFallback;
    }

    public String getPhone() {
        return user != null ? user.getPhoneNumber() : phoneFallback;
    }
}
