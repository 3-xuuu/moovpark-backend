package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmEmailKind;
import com.moovpark.moovparkbackend.models.enums.CrmLifecycle;
import com.moovpark.moovparkbackend.models.enums.CrmSlaStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.utils.EncryptedStringConverter;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Nationalized;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Khách hàng của CRM email nội bộ Moov — thường là một trung tâm (hoặc người phụ trách trung tâm đó).
 *
 * <p>Khác {@link Lead} (phụ huynh của MỘT tenant, scope theo partner): bảng này không có tenant, chỉ
 * SYSTEM_ADMIN / SYSTEM_SALES / SYSTEM_MARKETING đọc được. {@code partner_id} chỉ là liên kết tham khảo
 * khi khách chính là một trung tâm đã có trên hệ thống.</p>
 *
 * <p>WHY email mã hoá + {@link #emailHash}: giống {@code leads}/{@code partners} — email không nằm plaintext
 * trong DB; tra cứu và chống trùng đi qua blind index (exact match, không tìm theo chuỗi con).</p>
 */
// WHY DynamicUpdate: mặc định Hibernate ghi TẤT CẢ cột khi lưu một khách. Một luồng đọc khách, làm việc lâu rồi lưu sẽ
// ghi đè cả những cột luồng khác vừa đổi (webhook ghi bounced_at, sales đổi giai đoạn). Chỉ ghi cột đã đổi thì hai việc
// khác cột không đè nhau. Các luồng không sở hữu cột (webhook, thư đến, điểm) còn dùng UPDATE có mục tiêu ở repository.
@DynamicUpdate
@Entity
@Table(name = "crm_contacts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmContact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Nationalized
    @Column(name = "center_name")
    private String centerName;

    @Nationalized
    @Column(name = "contact_name")
    private String contactName;

    @Column(name = "email", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = EncryptedStringConverter.class)
    private String email;

    /**
     * REAL (địa chỉ khách cung cấp) hoặc PLACEHOLDER (địa chỉ giữ chỗ cho lead chỉ có SĐT). Cột hẹp để mọi truy vấn
     * gửi thư loại PLACEHOLDER mà không phải suy theo domain.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "email_kind", nullable = false, length = 20)
    @Builder.Default
    private CrmEmailKind emailKind = CrmEmailKind.REAL;

    /** HMAC-SHA256(email chuẩn hoá) — UNIQUE, là khoá chống trùng khi đồng bộ và nhập file. */
    @Column(name = "email_hash", nullable = false, length = 64)
    private String emailHash;

    @Column(name = "phone", columnDefinition = "TEXT")
    @Convert(converter = EncryptedStringConverter.class)
    private String phone;

    @Column(length = 120)
    private String province;

    /** ISO-2 chữ hoa (VN, SG...). Chuẩn hoá lúc ghi bằng {@code CrmCountries}; khoá của phạm vi dữ liệu và chia lead. */
    @Column(length = 10)
    private String country;

    /**
     * Mã tỉnh/thành trong {@code crm_subdivisions}, suy từ {@code province}. Trống khi không khớp: khách đó chia theo cả
     * nước thay vì rơi vào khoảng không.
     */
    @Column(name = "subdivision_code", length = 40)
    private String subdivisionCode;

    /**
     * Đã xoá dữ liệu cá nhân theo yêu cầu (GDPR Điều 17): dòng chỉ còn là bản ghi ẩn danh, giữ {@code emailHash} để chặn
     * nhập lại. Không được sửa hay gửi thư cho khách đã xoá.
     */
    @Column(name = "erased_at")
    private LocalDateTime erasedAt;

    /** Lúc giao cho người phụ trách hiện tại: gốc của hạn nhận lead và SLA. Null khi chưa gán. */
    @Column(name = "owner_assigned_at")
    private LocalDateTime ownerAssignedAt;

    /**
     * PENDING (người được giao chưa bấm Nhận), ACCEPTED, ESCALATED (hết lượt tự chia lại, chờ giám đốc). Null = chưa có
     * người phụ trách. Cột lọc nhanh; nguồn sự thật là {@code crm_lead_assignments}. Ghi qua {@code CrmAssignmentService}.
     */
    @Column(name = "assignment_status", length = 12)
    private String assignmentStatus;

    /** Hạn nhận của lần gán đang PENDING; null khi không chờ nhận. Ghi cùng {@link #assignmentStatus}. */
    @Column(name = "accept_expires_at")
    private LocalDateTime acceptExpiresAt;

    /** HMAC của SĐT đã chuẩn hoá E.164 để tìm khách trùng; ghi qua {@code CrmContactService}, không bao giờ trả ra ngoài. */
    @Column(name = "phone_hash", length = 64)
    private String phoneHash;

    /** Id người dùng Zalo (theo OA) để ghép tin Zalo đến. Duy nhất. Bị xoá khi khách xoá dữ liệu (GDPR). */
    @Column(name = "zalo_user_id", length = 40)
    private String zaloUserId;

    /** Số WhatsApp (wa_id) để ghép tin WhatsApp đến. Duy nhất. Bị xoá khi khách xoá dữ liệu (GDPR). */
    @Column(name = "whatsapp_user_id", length = 40)
    private String whatsAppUserId;

    /** Lần cuối khách trả lời bằng thư thật (thư tự động không tính). */
    @Column(name = "last_replied_at")
    private LocalDateTime lastRepliedAt;

    /** SLA phản hồi (Phase C): bắt đầu khi gán người phụ trách hoặc khi khách gửi thư/tin mới. */
    @Enumerated(EnumType.STRING)
    @Column(name = "sla_status", nullable = false, length = 10)
    @Builder.Default
    private CrmSlaStatus slaStatus = CrmSlaStatus.NONE;

    /** Lúc bắt đầu lần đo hiện tại (giờ máy chủ). */
    @Column(name = "sla_started_at")
    private LocalDateTime slaStartedAt;

    /** Hạn phản hồi, đã cộng giờ làm việc của nước khách (giờ máy chủ). */
    @Column(name = "sla_due_at")
    private LocalDateTime slaDueAt;

    /** Lần phản hồi đầu tiên của người phụ trách trong lần đo hiện tại. */
    @Column(name = "first_response_at")
    private LocalDateTime firstResponseAt;

    /** Lúc hạn bị vượt; null khi chưa vượt. */
    @Column(name = "sla_breached_at")
    private LocalDateTime slaBreachedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CrmSource source;

    /** Id bản ghi gốc (partners.id, employer_inquiries.id) để đồng bộ lại không tạo trùng. */
    @Column(name = "source_ref_id")
    private Integer sourceRefId;

    @Column(name = "partner_id")
    private Integer partnerId;

    /** Nguồn/đồng ý nhận thư (NĐ 13/2023): bắt buộc khi nhập file, ghi lại để truy vết. */
    @Column(name = "consent_note", length = 500)
    private String consentNote;

    /**
     * Nội dung form nguồn (form_id, campaign, ad_id, câu hỏi tuỳ biến của Lead Ads). Tách khỏi {@link #consentNote}:
     * đây là dữ liệu bán hàng, không phải căn cứ pháp lý.
     */
    @Nationalized
    @Column(name = "source_note", columnDefinition = "TEXT")
    private String sourceNote;

    /**
     * Đồng ý nhận thư MARKETING (chiến dịch). Thư 1-1 do nhân viên chủ động viết không cần đồng ý này. Chỉ GRANTED mới
     * vào chiến dịch. Đổi qua {@code CrmContactService#changeConsent} để có căn cứ và nhật ký.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "marketing_consent", nullable = false, length = 20)
    @Builder.Default
    private CrmConsent marketingConsent = CrmConsent.NOT_GIVEN;

    @Column(name = "consent_basis", length = 500)
    private String consentBasis;

    @Column(name = "consent_at")
    private LocalDateTime consentAt;

    @Column(name = "consent_by_user_id")
    private Integer consentByUserId;

    /** Trung tâm người này thuộc về (Phase B). Null trước khi chạy backfill. */
    @Column(name = "account_id")
    private Integer accountId;

    /**
     * Vòng đời marketing → sales. Tự động chỉ đi lên; ghi bằng UPDATE có mục tiêu của repository
     * ({@code raiseLifecycle}) để không đè điều người khác vừa đặt.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 14)
    @Builder.Default
    private CrmLifecycle lifecycle = CrmLifecycle.LEAD;

    /** Sales phụ trách. NULL = chưa gán. Mọi nhân viên CRM vẫn thấy khách này. */
    @Column(name = "owner_user_id")
    private Integer ownerUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CrmStage stage = CrmStage.NEW;

    @Nationalized
    @Column(name = "lost_reason", length = 500)
    private String lostReason;

    @Column(name = "expected_value", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal expectedValue = BigDecimal.ZERO;

    /** Điểm tiềm năng, cộng dồn theo hành vi (bấm link, trả lời). Tính ở bước 2. */
    @Column(nullable = false)
    @Builder.Default
    private Integer score = 0;

    @Column(name = "next_follow_up_at")
    private LocalDateTime nextFollowUpAt;

    @Column(name = "last_activity_at")
    private LocalDateTime lastActivityAt;

    /** Ba mốc chặn gửi: khác NULL = không bao giờ gửi chiến dịch cho khách này nữa. */
    @Column(name = "unsubscribed_at")
    private LocalDateTime unsubscribedAt;

    @Column(name = "bounced_at")
    private LocalDateTime bouncedAt;

    @Column(name = "complained_at")
    private LocalDateTime complainedAt;

    // BatchSize: danh sách 50-100 khách nạp tag bằng 1 câu IN thay vì 1 câu cho mỗi khách (N+1).
    @ElementCollection(fetch = FetchType.LAZY)
    @org.hibernate.annotations.BatchSize(size = 100)
    @CollectionTable(name = "crm_contact_tags", joinColumns = @JoinColumn(name = "contact_id"))
    @Column(name = "tag", length = 60)
    @Builder.Default
    private Set<String> tags = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * Có được gửi thư hàng loạt cho khách này không: không bị chặn (huỷ đăng ký, bounce, báo spam) VÀ có đồng ý.
     * Thư 1-1 do nhân viên chủ động vẫn cho phép.
     */
    public boolean canReceiveCampaign() {
        return !isBlockedFromCampaigns() && marketingConsent == CrmConsent.GRANTED;
    }

    /**
     * Hẹn liên hệ lại đã tới hạn mà nhân viên vừa liên hệ khách thì coi như đã xử lý: xoá hẹn để khách không nằm mãi trong
     * "cần theo dõi". Hẹn còn ở tương lai thì giữ.
     */
    public void clearFollowUpIfDue(LocalDateTime now) {
        if (nextFollowUpAt != null && !nextFollowUpAt.isAfter(now)) {
            nextFollowUpAt = null;
        }
    }

    /** Mốc chặn cứng, không phụ thuộc đồng ý. Email giả của lead chỉ có SĐT cũng là chặn cứng. */
    public boolean isBlockedFromCampaigns() {
        return emailKind == CrmEmailKind.PLACEHOLDER
                || unsubscribedAt != null || bouncedAt != null || complainedAt != null;
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        syncEmailIndex();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        syncEmailIndex();
    }

    private void syncEmailIndex() {
        // Khách đã xoá theo GDPR: email_hash là khoá chặn nhập lại, giữ nguyên hash gốc dù email đã thành chuỗi giả.
        if (erasedAt != null) return;
        var idIndex = IdentityBlindIndex.instance();
        if (idIndex != null) this.emailHash = idIndex.hash(email);
    }
}
