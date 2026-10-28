package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmStage;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Lịch sử đổi giai đoạn của khách — nguồn cho báo cáo tỉ lệ chốt và dòng thời gian. Chỉ thêm, không sửa. */
@Entity
@Table(name = "crm_stage_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmStageEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "contact_id", nullable = false)
    private Integer contactId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_stage", length = 20)
    private CrmStage fromStage;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_stage", nullable = false, length = 20)
    private CrmStage toStage;

    @Column(name = "actor_user_id")
    private Integer actorUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
