package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Một trung tâm (tổ chức) trong CRM: gom nhiều người liên hệ ({@link CrmContact#getAccountId()}) và nhiều
 * {@link CrmDeal}. {@code partnerId} nối với tenant MoovOS khi trung tâm đã dùng nền tảng (khối 360°).
 *
 * <p>WHY DynamicUpdate: cùng lý do với {@link CrmContact}: chỉ ghi cột đã đổi để hai luồng sửa khác cột không đè nhau.</p>
 */
@DynamicUpdate
@Entity
@Table(name = "crm_accounts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Nationalized
    @Column(nullable = false)
    private String name;

    /** {@code CrmText.fold(name)}; khoá gom khách cùng trung tâm trong cùng nước. */
    @Column(name = "name_key", nullable = false)
    private String nameKey;

    /** ISO-2 chữ hoa, khoá của phạm vi dữ liệu. */
    @Column(nullable = false, length = 10)
    private String country;

    @Column(name = "subdivision_code", length = 40)
    private String subdivisionCode;

    /** Duy nhất: một tenant chỉ thuộc một account. */
    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "owner_user_id")
    private Integer ownerUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
