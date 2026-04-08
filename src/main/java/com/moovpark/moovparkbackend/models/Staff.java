package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.StaffRole;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Staff — Nhân viên thuộc Partner (gộp Reception, Academic, Sales, Gate Scanner).
 * <p>
 * WHY: .NET legacy tách 4 bảng (Staff, Reception, Academic, Sales) với ~95% fields trùng.
 * Java gộp thành 1 entity duy nhất, phân biệt qua {@link StaffRole}.
 * <p>
 * WHY không duplicate fullName/phone/email:
 * Dữ liệu cá nhân chỉ nằm ở User (Single Source of Truth).
 * Lấy qua JOIN FETCH khi cần — tránh data sync issues.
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

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private StaffRole role;

    @Column(length = 100)
    private String position;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = false;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    // --- Domain helpers ---

    /** Lấy tên từ User (Single Source of Truth). */
    public String getFullName() {
        return user != null ? user.getFullName() : null;
    }

    /** Lấy email từ User. */
    public String getEmail() {
        return user != null ? user.getEmail() : null;
    }

    /** Lấy phone từ User. */
    public String getPhone() {
        return user != null ? user.getPhoneNumber() : null;
    }
}
