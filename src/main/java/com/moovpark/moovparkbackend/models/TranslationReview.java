package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Audit/queue row cho moi field translatable cua tenant.
 *
 * WHY tach table rieng thay vi them 3 cot (status, reviewed_at, reviewed_by) vao 10+ entity?
 *   â†’ Translation review la cross-cutting workflow. Bloat 10 table â†’ 30 cot redundant
 *     + 10 migration. 1 table tap trung de query "tat ca pending review", filter theo
 *     partner, audit ai duyet luc nao.
 *   â†’ I18n CACHE van nam o entity goc (Partner.introductionI18n, Faq.questionI18n...)
 *     â†’ FE doc 1 query, khong can JOIN. TranslationReview chi la metadata.
 *
 * WHY unique (entity_type, entity_id, field_name)?
 *   â†’ Moi field chi co 1 review record. Khi admin sua source â†’ listener UPDATE row
 *     thay vi insert duplicate. Tranh queue len giai khi 1 field re-translate nhieu lan.
 *
 * WHY luu source_text snapshot?
 *   â†’ Admin xem review co the can biet "luc dich text source la gi" (entity goc co the
 *     da bi sua tiep). Snapshot tai thoi diem dich â†’ context dung cho admin so sanh.
 */
@Entity
@Table(
    name = "translation_reviews",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_translation_review_target",
        columnNames = {"entity_type", "entity_id", "field_name"}
    ),
    indexes = {
        @Index(name = "idx_translation_review_status", columnList = "status"),
        @Index(name = "idx_translation_review_partner", columnList = "partner_id, status")
    }
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TranslationReview extends BaseEntity {

    @Column(name = "entity_type", nullable = false, length = 40)
    private String entityType;

    @Column(name = "entity_id", nullable = false)
    private Integer entityId;

    // length=100: landing_copy dùng dotted key (vd "flagship.testimonials.headingHighlight")
    // dài hơn field name thường → nới rộng tránh insert overflow khi thêm key catalog mới.
    @Column(name = "field_name", nullable = false, length = 100)
    private String fieldName;

    /** Denorm tu Partner cha â†’ cho phep filter "review cua tenant X" qua 1 query, khong join. */
    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "source_lang", length = 8)
    private String sourceLang;

    /** Snapshot source text luc Azure dich. Entity goc co the bi sua tiep â€” cho phep so sanh. */
    @Column(name = "source_text", columnDefinition = "TEXT")
    private String sourceText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private TranslationStatus status = TranslationStatus.PENDING;

    /**
     * Ban dich may dang CHO DUYET (map lang -> text). Null khi khong co gi cho.
     *
     * <p>WHY de o day ma khong ghi thang vao entity? Cot {@code *_i18n} tren entity chinh
     * la thu FE doc de hien thi — ghi vao do la xuat ban ngay. Tach ban nhap ra day giup
     * cot {@code *_i18n} mang dung mot nghia: "ban DANG hien thi, da duoc duyet". Duyet =
     * copy tu day sang do, khong doi mot dong nao o duong doc.</p>
     *
     * <p>Chi duoc dung khi tenant bat {@code Partner.requireTranslationApproval}.</p>
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "draft_i18n", columnDefinition = "TEXT")
    private java.util.Map<String, String> draftI18n;

    /**
     * Dấu vân tay của bản gốc tại thời điểm bản dịch của TỪNG ngôn ngữ được tạo: {@code {lang: sha256(sourceLang \0 sourceText)}}.
     *
     * <p>WHY theo từng ngôn ngữ chứ không dùng chung {@link #sourceText}? Không còn auto-dịch nên các ngôn ngữ được dịch ở
     * những thời điểm khác nhau: bản gốc đổi giữa lần dịch {@code fr} và lần dịch {@code en} thì {@code fr} lỗi thời còn
     * {@code en} thì không. Hàng cũ (Azure) chưa có map này: xem {@code TranslationFreshness} về cách suy ra từ
     * {@link #sourceText}.</p>
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "translated_hashes", columnDefinition = "TEXT")
    private java.util.Map<String, String> translatedHashes;

    @Column(name = "reviewed_at")
    private java.time.LocalDateTime reviewedAt;

    @Column(name = "reviewed_by")
    private Integer reviewedBy;

    /**
     * TC-F-10: user whose save put this text in the review queue. Nullable: rows from before the column existed, and
     * saves made by a job rather than a signed-in user, have none. Reject notifies this user plus the tenant owner.
     */
    @Column(name = "submitted_by_user_id")
    private Integer submittedByUserId;

    /** TC-F-10: reason entered by the reviewer when rejecting a draft. */
    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;
}
