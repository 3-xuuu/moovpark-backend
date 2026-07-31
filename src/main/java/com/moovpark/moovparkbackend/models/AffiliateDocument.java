package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AffiliateDocType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 1 chứng từ hồ sơ affiliate (CCCD, ĐKKD, xác nhận ngân hàng...). Tách bảng
 * riêng khỏi {@link AffiliateAccount} vì mỗi tệp cần trạng thái thẩm định
 * ĐỘC LẬP — admin có thể duyệt CCCD nhưng bắt nộp lại ĐKKD; nhét N cột URL lên
 * account sẽ không lưu nổi ai duyệt lúc nào và mỗi loại tệp mới lại 1 migration.
 */
@Entity
@Table(name = "affiliate_documents")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AffiliateDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "affiliate_id", nullable = false)
    private Long affiliateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 30)
    private AffiliateDocType docType;

    @Column(name = "file_url", nullable = false, length = 500)
    private String fileUrl;

    @Column(name = "uploaded_at", updatable = false)
    @Builder.Default
    private LocalDateTime uploadedAt = LocalDateTime.now();

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "verified_by_user_id")
    private Integer verifiedByUserId;

    @Column(name = "reject_reason", length = 255)
    private String rejectReason;
}
