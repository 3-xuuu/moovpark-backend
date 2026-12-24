package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.utils.EncryptedStringConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Một phong bì DocuSign của hợp đồng Affiliate hoặc thoả thuận Master. */
@Entity
@Table(name = "contract_signings")
@Getter
@Setter
public class ContractSigning {

    public static final String SENT = "sent";
    public static final String COMPLETED = "completed";
    public static final String DECLINED = "declined";
    public static final String VOIDED = "voided";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ContractKind kind;

    @Column(name = "subject_id", nullable = false)
    private Long subjectId;

    @Column(name = "envelope_id", nullable = false, length = 64)
    private String envelopeId;

    @Column(nullable = false, length = 32)
    private String status;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "signer_name", nullable = false, columnDefinition = "TEXT")
    private String signerName;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "signer_email", nullable = false, columnDefinition = "TEXT")
    private String signerEmail;

    /** Nội dung đã đem ký. */
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "terms_json", nullable = false, columnDefinition = "TEXT")
    private String termsJson;

    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sentAt;

    @Column(name = "signer_signed_at")
    private LocalDateTime signerSignedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public boolean isCompleted() {
        return completedAt != null;
    }

    /** Còn chờ ký: chưa xong, chưa bị từ chối hay huỷ. */
    public boolean isOpen() {
        return !isCompleted() && !DECLINED.equalsIgnoreCase(status) && !VOIDED.equalsIgnoreCase(status)
                && !COMPLETED.equalsIgnoreCase(status);
    }
}
