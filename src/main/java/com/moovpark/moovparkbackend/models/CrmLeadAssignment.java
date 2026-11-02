package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Một lần gán khách (lead) cho một sales. PENDING cho tới khi người nhận bấm Nhận, từ chối, hoặc quá hạn.
 * Mỗi khách chỉ có một dòng PENDING (chỉ mục duy nhất một phần trong migration).
 */
@Entity
@Table(name = "crm_lead_assignments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmLeadAssignment {

    /** Ai/cái gì tạo lần gán này. */
    public static final String VIA_ROUTING = "ROUTING";
    public static final String VIA_MANAGER = "MANAGER";
    public static final String VIA_TRANSFER = "TRANSFER";
    /** Sales tự nhận từ kho chưa gán của vùng: ACCEPTED ngay, không qua PENDING. */
    public static final String VIA_CLAIM = "CLAIM";
    public static final String VIA_IMPORT = "IMPORT";

    public static final String PENDING = "PENDING";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String DECLINED = "DECLINED";
    public static final String EXPIRED = "EXPIRED";
    public static final String CANCELLED = "CANCELLED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contact_id", nullable = false)
    private Integer contactId;

    @Column(name = "to_user_id", nullable = false)
    private Integer toUserId;

    @Column(name = "from_user_id")
    private Integer fromUserId;

    @Column(nullable = false, length = 12)
    private String via;

    @Column(nullable = false, length = 12)
    private String status;

    @Column(name = "reason_code", length = 30)
    private String reasonCode;

    @Column(name = "reason_text", length = 500)
    private String reasonText;

    @Column(nullable = false)
    @Builder.Default
    private int attempt = 1;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "decided_by")
    private Integer decidedBy;
}
