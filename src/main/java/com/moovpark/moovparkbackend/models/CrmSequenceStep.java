package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmSequenceChannel;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceKind;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceThreadMode;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Một bước của chuỗi. Bước MANUAL dùng {@code channel} + {@code title} để runner tạo việc cho sales; bước AUTO_EMAIL
 * (Phase 7b) dùng {@code templateId} + {@code threadMode}. {@code delayWorkingDays} tính từ lúc bước trước xong (bước 1
 * tính từ lúc đăng ký).
 */
@Entity
@Table(name = "crm_sequence_steps")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmSequenceStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "sequence_id", nullable = false)
    private Integer sequenceId;

    @Column(name = "step_no", nullable = false)
    private Integer stepNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CrmSequenceKind kind = CrmSequenceKind.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private CrmSequenceChannel channel;

    @Nationalized
    @Column(length = 255)
    private String title;

    /** Phase 7b: mẫu 1:1 dùng cho bước AUTO_EMAIL. Bước MANUAL luôn null. */
    @Column(name = "template_id")
    private Integer templateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "thread_mode", length = 10)
    private CrmSequenceThreadMode threadMode;

    @Column(name = "delay_working_days", nullable = false)
    @Builder.Default
    private Integer delayWorkingDays = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
