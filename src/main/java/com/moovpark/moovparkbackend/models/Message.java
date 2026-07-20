package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Tin nháº¯n ná»™i bá»™ giá»¯a cÃ¡c user trong há»‡ thá»‘ng.
 * WHY: SenderId vÃ  ReceiverId trá» Ä‘áº¿n User.id (Integer).
 * sentAt lÃ  business field (thá»i Ä‘iá»ƒm gá»­i), khÃ¡c vá»›i createdAt audit tá»« BaseEntity.
 */
@Entity
@Table(name = "messages")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Message extends BaseEntity {

    @Column(name = "sender_id")
    private Integer senderId;

    @Column(name = "receiver_id")
    private Integer receiverId;

    @Column(name = "message_text", columnDefinition = "TEXT")
    private String messageText;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "is_read")
    @Builder.Default
    private Boolean isRead = false;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /**
     * Group chat room key — {@code "class_<classId>"}. NULL cho tin nhắn 1-1
     * (lịch sử 1-1 vẫn resolve theo cặp sender/receiver). Khi set, đây là tin
     * nhắn nhóm lớp: {@link #receiverId} = null (không có 1 người nhận duy nhất).
     */
    @Column(name = "room_name", length = 64)
    private String roomName;

    /**
     * Card lịch họp nhúng trong chat lớp — trỏ tới {@link ClassMeeting#getId()}.
     * NULL cho tin nhắn thường. Khi set: FE render card RSVP thay bubble text,
     * {@link #messageText} chứa tiêu đề lịch để list hội thoại vẫn có preview.
     */
    @Column(name = "meeting_id")
    private Integer meetingId;

    /**
     * Tệp đính kèm (ảnh / tài liệu) — key tương đối hoặc URL tuyệt đối; FE chạy
     * qua resolveAssetUrl. NULL cho tin text thuần. {@link #messageText} được phép
     * rỗng khi có đính kèm (gửi mỗi ảnh không kèm chữ).
     */
    @Column(name = "attachment_url", columnDefinition = "TEXT")
    private String attachmentUrl;

    /** {@code "image"} → render thumbnail; {@code "file"} → chip tải kèm tên. */
    @Column(name = "attachment_type", length = 16)
    private String attachmentType;

    /** Tên gốc của tệp — hiển thị + đặt tên khi tải. Chỉ có nghĩa với type {@code "file"}. */
    @Column(name = "attachment_name", length = 255)
    private String attachmentName;

    /**
     * Kích thước file gốc người dùng chọn (byte) — dùng để PlanQuotaValidator SUM
     * dung lượng đang dùng theo root tenant (xem QuotaResource.ATTACHMENT_STORAGE_MB).
     * NULL cho tin không có đính kèm. Ghi kích thước GỐC (trước resize/re-encode
     * trên GCS) — đơn giản hoá, chấp nhận quota hơi conservative so với dung
     * lượng thật đã lưu.
     */
    @Column(name = "attachment_size_bytes")
    private Long attachmentSizeBytes;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id", insertable = false, updatable = false)
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiver_id", insertable = false, updatable = false)
    private User receiver;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
