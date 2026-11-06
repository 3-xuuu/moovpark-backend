package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmStage;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Nationalized;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Một cơ hội bán cho một {@link CrmAccount}. Giữ 6 giai đoạn của {@link CrmStage}. Giá trị và tiền tệ nằm ở đây thay vì
 * trên khách ({@code crm_contacts.expected_value} chỉ còn là bản sao của deal chính cho màn cũ).
 */
@DynamicUpdate
@Entity
@Table(name = "crm_deals")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmDeal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "account_id", nullable = false)
    private Integer accountId;

    /**
     * Chỉ để JOIN trong Specification (vùng của deal là vùng của account). Không ghi qua đây, ghi bằng {@link #accountId}.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", insertable = false, updatable = false)
    private CrmAccount account;

    @Column(name = "primary_contact_id")
    private Integer primaryContactId;

    /** Chỉ để JOIN trong Specification (hoạt động cuối và hẹn liên hệ lại của khách chính). Ghi bằng {@link #primaryContactId}. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "primary_contact_id", insertable = false, updatable = false)
    private CrmContact primaryContact;

    @Column(name = "owner_user_id")
    private Integer ownerUserId;

    /** Bản sao của account.country để lọc phạm vi dữ liệu không phải join. Đổi nước của account thì cập nhật theo. */
    @Column(nullable = false, length = 10)
    private String country;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CrmStage stage = CrmStage.NEW;

    @Column(nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal value = BigDecimal.ZERO;

    /** VND cho VN, USD cho nước khác (xem {@code CurrencyResolver}). Không quy đổi giữa hai loại. */
    @Column(nullable = false, length = 3)
    private String currency;

    /** NEW (khách mới) hoặc RENEWAL (gia hạn): bảng % hoa hồng tách theo loại này. */
    @Column(name = "deal_kind", nullable = false, length = 10)
    @Builder.Default
    private String dealKind = "NEW";

    @Column(name = "expected_close_on")
    private LocalDate expectedCloseOn;

    @Column(name = "lost_reason_code", length = 40)
    private String lostReasonCode;

    @Nationalized
    @Column(name = "lost_note", length = 500)
    private String lostNote;

    @Column(name = "stage_entered_at", nullable = false)
    private LocalDateTime stageEnteredAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isOpen() {
        return !stage.isClosed();
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (stageEnteredAt == null) stageEnteredAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
