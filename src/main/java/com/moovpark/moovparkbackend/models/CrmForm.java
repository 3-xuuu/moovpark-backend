package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmFormIdentityRule;
import com.moovpark.moovparkbackend.models.enums.CrmFormKind;
import com.moovpark.moovparkbackend.models.enums.CrmFormStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Form công khai do marketing tạo trong CRM (Phase F). Người điền vào thẳng CRM thành khách; câu trả lời nằm ở
 * {@link CrmFormSubmission}.
 *
 * <p>WHY {@code fields} là một cột JSON chứ không phải bảng: trình soạn luôn đọc và lưu cả danh sách câu hỏi một lần (như
 * các khối của mẫu thư), không ai truy vấn từng câu hỏi riêng; lưu nguyên tử và {@code @Version} chặn hai người sửa đè
 * nhau. Câu trả lời tự mô tả (key, nhãn, loại) nên sửa form sau này không làm hỏng câu trả lời cũ.</p>
 */
@Entity
@Table(name = "crm_forms")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmForm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CrmFormKind kind = CrmFormKind.GENERIC;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CrmFormStatus status = CrmFormStatus.DRAFT;

    @Column(nullable = false, length = 5)
    @Builder.Default
    private String locale = "en";

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** JSON: danh sách {@code CrmFormFields.Field}. */
    @Column(nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String fields = "[]";

    @Column(name = "fields_version", nullable = false)
    @Builder.Default
    private int fieldsVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "identity_rule", nullable = false, length = 20)
    @Builder.Default
    private CrmFormIdentityRule identityRule = CrmFormIdentityRule.EMAIL_OR_PHONE;

    @Column(name = "default_country", length = 2)
    private String defaultCountry;

    /** false: câu trả lời vào hồ sơ khách nhưng không hiện ở Hộp thư (form sự kiện đông người). */
    @Column(name = "inbox_item", nullable = false)
    @Builder.Default
    private boolean inboxItem = true;

    @Column(name = "success_message", columnDefinition = "TEXT")
    private String successMessage;

    @Column(name = "success_redirect_url", length = 500)
    private String successRedirectUrl;

    @Column(name = "closes_at")
    private LocalDateTime closesAt;

    @Column(name = "max_responses")
    private Integer maxResponses;

    @Column(name = "one_per_email", nullable = false)
    private boolean onePerEmail;

    @Column(name = "receipt_enabled", nullable = false)
    private boolean receiptEnabled;

    @Column(name = "receipt_subject", length = 200)
    private String receiptSubject;

    @Column(name = "receipt_body", columnDefinition = "TEXT")
    private String receiptBody;

    // ───────────── Phase F2: form sự kiện ─────────────

    @Column(name = "event_starts_at")
    private java.time.OffsetDateTime eventStartsAt;

    @Column(name = "event_ends_at")
    private java.time.OffsetDateTime eventEndsAt;

    /** Múi giờ IANA của sự kiện: giờ hiện trong thư và trên vé theo múi giờ này, không theo người xem. */
    @Column(name = "event_timezone", length = 40)
    private String eventTimezone;

    @Column(name = "event_location", length = 300)
    private String eventLocation;

    /** Link họp online: chỉ hiện trên vé và trong thư, không bao giờ ở trang công khai. */
    @Column(name = "event_online_url", length = 500)
    private String eventOnlineUrl;

    @Column
    private Integer capacity;

    @Column(name = "waitlist_enabled", nullable = false)
    @Builder.Default
    private boolean waitlistEnabled = true;

    /** Các mốc nhắc, phút trước giờ bắt đầu, cách nhau dấu phẩy ("1440,60"). */
    @Column(name = "reminder_offsets_min", nullable = false, length = 40)
    @Builder.Default
    private String reminderOffsetsMin = "1440,60";

    // ───────────── giao diện riêng của form (V210) ─────────────

    /** URL logo đã tải lên kho công khai của hệ thống. Null = dùng giao diện MoovPark. */
    @Column(name = "theme_logo_url", length = 500)
    private String themeLogoUrl;

    @Column(name = "theme_cover_url", length = 500)
    private String themeCoverUrl;

    /** Màu nhấn #RRGGBB (nút, liên kết). */
    @Column(name = "theme_accent", length = 7)
    private String themeAccent;

    /** Màu nền #RRGGBB (khung form, dải đầu thư). */
    @Column(name = "theme_background", length = 7)
    private String themeBackground;

    @Column(name = "theme_footer", length = 1000)
    private String themeFooter;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "updated_by")
    private Integer updatedBy;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "crm_form_tags", joinColumns = @JoinColumn(name = "form_id"))
    @Column(name = "tag", length = 60)
    @Builder.Default
    private Set<String> tags = new HashSet<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "crm_form_notify_users", joinColumns = @JoinColumn(name = "form_id"))
    @Column(name = "user_id")
    @Builder.Default
    private Set<Integer> notifyUserIds = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
