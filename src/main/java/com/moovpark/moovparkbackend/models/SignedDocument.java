package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.utils.EncryptedStringConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Bản PDF đã ký. Chỉ thêm dòng mới: ký lại hay đối ứng thì sinh bản mới, bản cũ còn nguyên. */
@Entity
@Table(name = "signed_documents")
@Getter
@Setter
public class SignedDocument {

    public static final String DOCUSIGN = "DOCUSIGN";
    public static final String DRAWN = "DRAWN";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ContractKind kind;

    @Column(name = "subject_id", nullable = false)
    private Long subjectId;

    @Column(nullable = false, length = 16)
    private String method;

    @Column(name = "envelope_id", length = 64)
    private String envelopeId;

    /** PDF dạng base64, mã hoá như dữ liệu cá nhân. */
    @Convert(converter = EncryptedStringConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    /** Dấu vân tay của PDF gốc để đối chiếu sau này. */
    @Column(nullable = false, length = 64)
    private String sha256;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
