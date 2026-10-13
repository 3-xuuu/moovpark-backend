package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.LeadSource;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Lead — phụ huynh tiềm năng CHƯA đăng ký học. Theo dõi từ lúc quan tâm đến
 * khi chốt (WON → thành {@link Student}) hoặc mất (LOST).
 *
 * <p>Khác {@link FranchiseInquiry} (lead nhượng quyền): lead này gắn phễu bán
 * hàng + gán SALES phụ trách + snapshot doanh thu để tính KPI.</p>
 */
@Entity
@Table(name = "leads")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Lead {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** Legacy mirror of {@link #sourcePartnerId}; kept while old scripts/API consumers migrate. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** Node where the lead first entered the system. Immutable attribution. */
    @Column(name = "source_partner_id", nullable = false)
    private Integer sourcePartnerId;

    /** Root/branch currently responsible for the lead. This is the visibility boundary. */
    @Column(name = "assigned_partner_id", nullable = false)
    private Integer assignedPartnerId;

    /** SALES phụ trách. NULL = chưa gán (lead public mới vào) → chờ claim/assign. */
    @Column(name = "assigned_staff_id")
    private Integer assignedStaffId;

    @Nationalized
    @Column(name = "parent_name", nullable = false)
    private String parentName;

    /** Mã hoá at rest — dedupe lead (findSiblingLeads) đi qua {@link #parentPhoneHash}. */
    @Column(name = "parent_phone", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String parentPhone;

    /** HMAC-SHA256(chữ số SĐT) — NULL = row cũ chưa backfill. */
    @Column(name = "parent_phone_hash", length = 64)
    private String parentPhoneHash;

    /** Mã hoá at rest — dedupe lead đi qua {@link #parentEmailHash} (lowercase). */
    @Column(name = "parent_email", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String parentEmail;

    @Column(name = "parent_email_hash", length = 64)
    private String parentEmailHash;

    @Nationalized
    @Column(name = "child_name")
    private String childName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private LeadSource source = LeadSource.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private LeadStage stage = LeadStage.NEW;

    /** Doanh thu dự kiến / thực. Snapshot lúc WON để KPI không đổi khi bảng giá thay đổi. */
    @Column(name = "expected_value", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal expectedValue = BigDecimal.ZERO;

    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String note;

    /** Phụ huynh quan tâm cái gì (khoá học / trại hè / tham quan). Chuỗi tự do từ form public. */
    @Nationalized
    @Column(length = 255)
    private String interests;

    /**
     * Ngày phụ huynh muốn ghé thăm. String chứ không phải LocalDate: form public
     * nhận cả ngày ISO lẫn chữ ("cuối tuần này"), và giữ nguyên chuỗi khách gõ
     * vẫn hơn ném 400 vì không parse được.
     */
    @Column(name = "preferred_visit_date", length = 50)
    private String preferredVisitDate;

    /** Học viên tạo ra khi WON (nullable — luồng ghi danh set sau). */
    @Column(name = "converted_student_id")
    private Integer convertedStudentId;

    /**
     * Hẹn liên hệ lại. Ở quá khứ = quá hạn. Nguồn cho màn "Cần liên hệ".
     * NULL = chưa đặt lịch — lead im lặng, không ai được nhắc.
     */
    @Column(name = "next_follow_up_at")
    private LocalDateTime nextFollowUpAt;

    /**
     * Mốc {@code occurredAt} của activity gần nhất. Denormalize từ
     * {@link LeadActivity} để thẻ kanban không phải quét bảng nhật ký.
     */
    @Column(name = "last_activity_at")
    private LocalDateTime lastActivityAt;

    /** Mốc "đã nhập học": có ghi danh ACTIVE. KPI phễu tính theo mốc này, không theo lúc chốt WON. */
    @Column(name = "enrolled_at")
    private LocalDateTime enrolledAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        syncContactIndex();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        syncContactIndex();
    }

    private void syncContactIndex() {
        var phoneIndex = com.moovpark.moovparkbackend.utils.PhoneBlindIndex.instance();
        if (phoneIndex != null) this.parentPhoneHash = phoneIndex.hash(parentPhone);
        var idIndex = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (idIndex != null) this.parentEmailHash = idIndex.hash(parentEmail);
    }
}
