package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Một đợt gửi thư hàng loạt. Chiến dịch cũ tạo là chụp người nhận ngay thành các hàng {@code crm_messages} QUEUED;
 * chiến dịch v2 (Phase 5) có thể nằm ở DRAFT, chụp người nhận lúc gửi/hẹn giờ. Sau khi chụp, sửa bộ lọc hay thêm khách
 * không làm đổi người nhận của đợt đó. {@code filters} là JSON bộ lọc lúc tạo, chỉ để tra cứu "đợt này gửi cho ai".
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

    // ───────── Phase 5: nháp, hẹn giờ, thị trường ─────────

    /**
     * Lúc job sẽ đưa chiến dịch DRAFT vào hàng đợi. Lưu UTC; có mốc này mà status vẫn DRAFT nghĩa là "đã hẹn giờ";
     * job đổi sang QUEUED khi tới hạn, nên không cần thêm trạng thái SCHEDULED vào CHECK constraint cũ.
     */
    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;

    /** Nội dung chụp lúc lưu/hẹn giờ: sửa mẫu sau đó không làm đổi thư đã duyệt. */
    @Column(name = "subject_snapshot", length = 255)
    private String subjectSnapshot;

    @Column(name = "body_markdown_snapshot", columnDefinition = "TEXT")
    private String bodyMarkdownSnapshot;

    /** Khung/thương hiệu chụp cùng lúc với tiêu đề + thân; sửa mẫu sau khi hẹn giờ không được đổi thư đã duyệt. */
    @Enumerated(EnumType.STRING)
    @Column(name = "layout_snapshot", length = 20)
    private com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout layoutSnapshot;

    @Column(name = "preheader_snapshot", length = 160)
    private String preheaderSnapshot;

    @Column(name = "hero_image_url_snapshot", length = 500)
    private String heroImageUrlSnapshot;

    @Column(name = "hero_alt_snapshot", length = 200)
    private String heroAltSnapshot;

    @Column(name = "cta_label_snapshot", length = 80)
    private String ctaLabelSnapshot;

    @Column(name = "cta_url_snapshot", length = 500)
    private String ctaUrlSnapshot;

    @Column(name = "locale_snapshot", length = 10)
    private String localeSnapshot;

    /** Khối chụp cùng lúc khi khung là BLOCKS. */
    @Column(name = "blocks_snapshot", columnDefinition = "TEXT")
    private String blocksSnapshot;

    /** Bộ lọc đã lưu làm nguồn người nhận; null = dùng {@link #filters}. */
    @Column(name = "audience_saved_view_id")
    private Integer audienceSavedViewId;

    /** Số người nhận người dùng đã xác nhận ở bước xem trước; lệch lúc gửi thì dừng để xem lại. */
    @Column(name = "expected_count")
    private Integer expectedCount;

    /**
     * Khoá chống tạo nháp lặp; duy nhất khi có giá trị. Giữ nguyên sau khi huỷ: retry cùng key trả lại chiến dịch đã huỷ
     * (không tạo trùng). Muốn lập chiến dịch mới thì dùng key mới.
     */
    @Column(name = "client_request_id", length = 64)
    private String clientRequestId;

    /** Khoá chống hẹn giờ lặp; được xoá khi huỷ để có thể đặt lịch lại với cùng key. */
    @Column(name = "schedule_request_id", length = 64)
    private String scheduleRequestId;

    /**
     * Thị trường của chiến dịch (ISO-2). Mỗi chiến dịch chỉ gửi cho một nước, dùng giờ và người gửi của nước đó.
     * NULL = chiến dịch tạo trước Phase 5, giữ hành vi cũ (không lọc nước).
     */
    @Column(length = 10)
    private String country;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
