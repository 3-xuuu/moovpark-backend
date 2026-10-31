package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Một đợt gửi thư hàng loạt. Người nhận được CHỤP lại lúc tạo thành các hàng {@code crm_messages} QUEUED
 * (mỗi khách một thư), nên sửa bộ lọc hay thêm khách sau đó không làm đổi người nhận của đợt này.
 * {@code filters} là JSON bộ lọc lúc tạo, chỉ để tra cứu "đợt này gửi cho ai".
 */
@Entity
@Table(name = "crm_campaigns")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmCampaign {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Nationalized
    @Column(nullable = false, length = 160)
    private String name;

    @Column(name = "template_id", nullable = false)
    private Integer templateId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String filters;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CrmCampaignStatus status = CrmCampaignStatus.QUEUED;

    @Column(name = "created_by_user_id", nullable = false)
    private Integer createdByUserId;

    @Column(name = "queued_at")
    private LocalDateTime queuedAt;

    /** Lúc outbox gửi thư đầu tiên của chiến dịch (chưa có = còn chờ tới lượt). */
    @Column(name = "started_at")
    private LocalDateTime startedAt;

    /** Lúc outbox thấy không còn thư nào chờ gửi và chuyển chiến dịch sang DONE. */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** Số khách khớp bộ lọc lúc tạo (kể cả người không được gửi). Null ở chiến dịch tạo trước V104_12. */
    @Column(name = "matching_count")
    private Integer matchingCount;
    /** Số khách khớp bộ lọc nhưng không được đưa vào chiến dịch (chưa đồng ý, đã huỷ, bounce, báo spam). */
    @Column(name = "excluded_count")
    private Integer excludedCount;
    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancelled_by_user_id")
    private Integer cancelledByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
