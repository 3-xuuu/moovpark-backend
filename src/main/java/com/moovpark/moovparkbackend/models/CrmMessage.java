package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Một thư trong CRM, gửi đi (OUT) hoặc nhận về (IN). Hàng OUT ở trạng thái QUEUED là hàng đợi gửi (outbox).
 *
 * <p>WHY {@code providerId} UNIQUE: id Resend trả về khi gửi, dùng để ghép webhook về đúng thư.
 * {@code replyToken} nằm trong địa chỉ {@code r+<token>@reply.moovpark.com} để thư trả lời tự tìm về đúng khách.</p>
 */
// WHY DynamicUpdate: outbox ghi trạng thái gửi còn webhook ghi mở/bấm/bounce cho cùng một thư; chỉ ghi cột đã đổi để
// hai bên không xoá kết quả của nhau.
@DynamicUpdate
@Entity
@Table(name = "crm_messages")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "contact_id", nullable = false)
    private Integer contactId;

    @Column(name = "campaign_id")
    private Integer campaignId;

    /** Lượt chuỗi đã tạo thư này; 7a chưa ghi, để 7b dùng cho bước AUTO_EMAIL. */
    @Column(name = "sequence_enrollment_id")
    private Long sequenceEnrollmentId;

    @Column(name = "template_id")
    private Integer templateId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private CrmMessageDirection direction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CrmMessageStatus status;

    @Column(name = "from_address", nullable = false)
    private String fromAddress;

    @Nationalized
    @Column(nullable = false)
    private String subject;

    @Column(columnDefinition = "TEXT")
    private String html;

    @Column(name = "text_body", columnDefinition = "TEXT")
    private String textBody;

    @Column(name = "provider_id", length = 100)
    private String providerId;

    @Column(name = "message_id", length = 500)
    private String messageId;

    @Column(name = "in_reply_to", length = 500)
    private String inReplyTo;

    @Column(name = "reply_token", length = 40)
    private String replyToken;

    @Column(name = "sent_by_user_id")
    private Integer sentByUserId;

    @Column(nullable = false)
    @Builder.Default
    private Integer attempts = 0;

    @Column(name = "next_attempt_at")
    private LocalDateTime nextAttemptAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    /** Lúc outbox giành thư để gửi; còn trong hạn thuê nghĩa là thư đang được gửi (huỷ chiến dịch không đụng tới). */
    @Column(name = "claimed_at")
    private LocalDateTime claimedAt;

    /** Mã lý do khi FAILED, xem {@code CrmOutboxService.FailureCode}. */
    @Column(name = "failure_code", length = 40)
    private String failureCode;

    /** Permanent / Transient / Undetermined / Suppressed (chỉ thư bounce). Cầu dao chỉ tính Permanent. */
    @Column(name = "bounce_type", length = 20)
    private String bounceType;

    /** Lúc khách huỷ đăng ký sau thư chiến dịch này: số liệu huỷ tính đúng chiến dịch. */
    @Column(name = "unsubscribed_at")
    private LocalDateTime unsubscribedAt;

    @Column(name = "opened_at")
    private LocalDateTime openedAt;

    @Column(name = "clicked_at")
    private LocalDateTime clickedAt;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    // Mốc thời gian từng bước gửi (V104_12): báo cáo chiến dịch đọc thẳng từ đây thay vì lục nhật ký sự kiện.
    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;
    @Column(name = "delayed_at")
    private LocalDateTime delayedAt;
    @Column(name = "bounced_at")
    private LocalDateTime bouncedAt;
    @Column(name = "complained_at")
    private LocalDateTime complainedAt;
    @Column(name = "failed_at")
    private LocalDateTime failedAt;
    /** Lúc khách trả lời thư này; thư tự động (vắng mặt) không tính. */
    @Column(name = "replied_at")
    private LocalDateTime repliedAt;
    /** Mã lý do không nhận được, xem {@link com.moovpark.moovparkbackend.services.crm.CrmDeliveryReasonClassifier}. */
    @Column(name = "reason_code", length = 40)
    private String reasonCode;
    @Column(name = "bounce_subtype", length = 40)
    private String bounceSubtype;
    /** Câu chữ nhà cung cấp trả về, đã che email. Chỉ để tra, không dùng để phân loại. */
    @Column(name = "provider_detail", length = 500)
    private String providerDetail;
    /** Phần sau @ của người nhận; email mã hoá nên ghi sẵn lúc xếp hàng để báo cáo nhóm theo domain được. */
    @Column(name = "recipient_domain", length = 255)
    private String recipientDomain;

    /** Khoá chống gửi hai lần cùng một yêu cầu; duy nhất theo người gửi. */
    @Column(name = "client_request_id", length = 64)
    private String clientRequestId;

    /** Giờ hẹn gửi của thư 1-1 (outbox đọc {@code nextAttemptAt}; cột này để hiện và để huỷ). */
    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;

    /** Header References của thư gửi đi (tối đa 10 id cuối của luồng) để Gmail/Outlook gom đúng luồng. */
    @Column(name = "references_header", columnDefinition = "TEXT")
    private String referencesHeader;

    /** Thư đến mà thư này trả lời (id nội bộ). */
    @Column(name = "reply_to_message_id")
    private Integer replyToMessageId;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String channel = "EMAIL";

    /** Hộp thư: lúc người phụ trách mở xem / đánh dấu đã xử lý. */
    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "read_by")
    private Integer readBy;

    @Column(name = "done_at")
    private LocalDateTime doneAt;

    @Column(name = "done_by")
    private Integer doneBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
