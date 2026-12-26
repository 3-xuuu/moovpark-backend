package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.utils.EncryptedStringConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Một lượt ký (phong bì DocuSign hoặc ký trên web) của hợp đồng Affiliate hoặc thoả thuận Master. */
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

    /** Ký ngay trên web; phong bì còn lại nằm ở DocuSign. */
    public static final String WEB_PREFIX = "web-";

    @Column(name = "otp_hash", length = 64)
    private String otpHash;

    @Column(name = "otp_sent_at")
    private LocalDateTime otpSentAt;

    @Column(name = "otp_attempts", nullable = false, updatable = false)
    private int otpAttempts;

    /** Ảnh chữ ký của khách (data URI PNG do máy chủ dựng từ nét vẽ). */
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "signature_image", columnDefinition = "TEXT")
    private String signatureImage;

    @Column(name = "signer_ip", length = 128)
    private String signerIp;

    @Column(name = "signer_agent")
    private String signerAgent;

    /** Số mã đã gửi trong ngày, để không xin mã mới mãi mà đoán. */
    @Column(name = "otp_sends", nullable = false)
    private int otpSends;

    /** Đầu cửa sổ 24 giờ đang đếm số mã. */
    @Column(name = "otp_window_at")
    private LocalDateTime otpWindowAt;

    /** Dấu vân tay của nội dung lúc khách ký, để bản cuối không đổi lời sau lưng họ. */
    @Column(name = "body_sha256", length = 64)
    private String bodySha256;

    @Column(name = "countersigned_by")
    private String countersignedBy;

    /** Hai thao tác cùng sửa một dòng (ví dụ gửi bản mới lúc đang ký đối ứng) thì bên sau bị từ chối. */
    @Version
    @Column(nullable = false)
    private long version;

    public boolean isWeb() {
        return envelopeId != null && envelopeId.startsWith(WEB_PREFIX);
    }

    public boolean isCompleted() {
        return completedAt != null;
    }

    /** Còn chờ ký: chưa xong, chưa bị từ chối hay huỷ. */
    public boolean isOpen() {
        return !isCompleted() && !DECLINED.equalsIgnoreCase(status) && !VOIDED.equalsIgnoreCase(status)
                && !COMPLETED.equalsIgnoreCase(status);
    }
}
