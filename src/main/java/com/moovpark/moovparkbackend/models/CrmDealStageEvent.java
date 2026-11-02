package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmStage;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Lịch sử đổi giai đoạn của deal. Chỉ thêm, không sửa: nguồn cho tỉ lệ chốt và thời gian ở từng giai đoạn. */
@Entity
@Table(name = "crm_deal_stage_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmDealStageEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deal_id", nullable = false)
    private Integer dealId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_stage", length = 20)
    private CrmStage fromStage;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_stage", nullable = false, length = 20)
    private CrmStage toStage;

    @Column(name = "actor_user_id")
    private Integer actorUserId;

    /** Mã lý do (lý do mất deal); null với các bước khác. */
    @Column(name = "reason_code", length = 40)
    private String reasonCode;

    /** Giá trị của deal lúc đổi giai đoạn: nguồn cho báo cáo "giá trị chốt" và "giá trị mất". */
    @Column(precision = 14, scale = 2)
    private java.math.BigDecimal value;

    /** DEAL (API deal), CONTACT (đường cũ của khách), SYSTEM (backfill). */
    @Column(length = 12)
    private String via;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
