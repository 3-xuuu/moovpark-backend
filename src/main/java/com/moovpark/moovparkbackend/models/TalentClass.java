package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import com.moovpark.moovparkbackend.models.enums.TalentClassStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Lớp phụ huynh đăng công khai (V181). Tách khỏi {@link TalentParentRequest} (yêu cầu gửi một trung tâm): lớp này là bản tin
 * cả chợ, có cấu trúc, liên hệ phụ huynh chỉ lộ cho bên được chọn.
 */
@Entity
@Table(name = "talent_classes")
@Getter @Setter @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class TalentClass extends BaseEntity {
    @Column(nullable = false, length = 160) private String slug;
    /** Mã TutorSubject hoặc OTHER:chữ. */
    @Column(nullable = false, length = 60) private String subject;
    @Column(nullable = false, length = 200) private String gradeLevels;
    @Column(nullable = false, columnDefinition = "TEXT") private String scheduleSlots;
    @Column(nullable = false) @Builder.Default private boolean online = false;
    @Column(nullable = false, length = 10) @Builder.Default private String country = "VN";
    @Column(length = 120) private String province;
    @Column(length = 120) private String district;
    @Column(nullable = false) private Integer feeAmount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private SalaryUnit feeUnit;
    @Column(nullable = false, length = 10) @Builder.Default private String feeCurrency = "VND";
    @Column(columnDefinition = "TEXT") private String note;

    @Column(nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String parentName;
    @Column(nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String parentPhone;
    @Column(nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String parentEmail;
    /** HMAC(email chữ thường): đếm số lớp đang mở của một email mà không giải mã. */
    @Column(nullable = false, length = 64) private String parentEmailHash;
    @Column(nullable = false) private LocalDateTime consentedAt;

    @Column(nullable = false) @Builder.Default private boolean isPublic = true;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private TalentClassStatus status;
    @Column(columnDefinition = "TEXT") private String riskFlags;
    @Column(length = 64) private String contentHash;
    @Column(columnDefinition = "TEXT") private String rejectionReason;
    private LocalDateTime reviewedAt;
    private Integer reviewedBy;
    @Column(nullable = false) @Builder.Default private int maxTakes = 5;
    private Integer chosenTakeId;
    private LocalDateTime publishedAt;
    @Column(nullable = false) private LocalDateTime expiresAt;

    public void publish() { status = TalentClassStatus.PUBLISHED; isPublic = true; publishedAt = LocalDateTime.now(); }
}
