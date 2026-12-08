package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.utils.EncryptedStringConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Một lượt điền form CRM. {@code answers} là ảnh chụp tự mô tả {@code [{key,label,type,value,text}]} và được MÃ HOÁ khi lưu
 * vì chứa chính email và SĐT người điền (cùng cách với cột email của khách). Không lưu IP.
 */
@Entity
@Table(name = "crm_form_submissions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmFormSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "form_id", nullable = false)
    private Integer formId;

    @Column(name = "contact_id", nullable = false)
    private Integer contactId;

    @Column(name = "message_id")
    private Integer messageId;

    @Column(name = "idempotency_key", nullable = false, length = 64)
    private String idempotencyKey;

    @Column(name = "fields_version", nullable = false)
    private int fieldsVersion;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    private String answers;

    @Column(name = "consent_checked", nullable = false)
    private boolean consentChecked;

    @Column(columnDefinition = "TEXT")
    private String utm;

    @Column(length = 500)
    private String referrer;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    @Column(name = "erased_at")
    private LocalDateTime erasedAt;

    // ───────────── Phase F2: vé sự kiện (null với form thường) ─────────────

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus status;

    /** Mã bí mật 256-bit của vé: ai có link là xem và huỷ được vé, nên không đoán được. */
    @Column(name = "ticket_token", length = 64, unique = true)
    private String ticketToken;

    /** Mã ngắn để gõ tay ở cửa khi không quét được QR. */
    @Column(name = "ticket_code", length = 12)
    private String ticketCode;

    @Column(name = "confirmation_sent_at")
    private LocalDateTime confirmationSentAt;

    @Column(name = "promoted_at")
    private LocalDateTime promotedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    /** "SELF" (người điền tự huỷ) hoặc "STAFF". */
    @Column(name = "cancelled_by", length = 10)
    private String cancelledBy;

    @Column(name = "checked_in_at")
    private LocalDateTime checkedInAt;

    @Column(name = "checked_in_by")
    private Integer checkedInBy;

    @PrePersist
    protected void onCreate() {
        if (submittedAt == null) submittedAt = LocalDateTime.now();
    }
}
