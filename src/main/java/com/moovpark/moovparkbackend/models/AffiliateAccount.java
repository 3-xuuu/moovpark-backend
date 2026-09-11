package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AffiliateEntityKind;
import com.moovpark.moovparkbackend.models.enums.AffiliateKycStatus;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Tài khoản đối tác giới thiệu (affiliate). 1 chủ thể (Partner/Investment/cá
 * nhân) ↔ 1 account, giữ mã referral duy nhất + thông tin nhận chi.
 *
 * WHY tách khỏi Partner thay vì thêm cột "affiliateCode" trực tiếp lên Partner?
 * -> Không phải Partner nào cũng là affiliate, và affiliate không nhất thiết
 *    phải là Partner (xem {@link AffiliateReferrerType}). Tách bảng riêng giữ
 *    Partner sạch, tránh 90% row có cột affiliate NULL.
 */
@Entity
@Table(name = "affiliate_accounts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AffiliateAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "referrer_type", nullable = false, length = 20)
    private AffiliateReferrerType referrerType;

    /** ID Partner/Investment đứng sau account này. NULL cho STANDALONE. */
    @Column(name = "referrer_ref_id")
    private Integer referrerRefId;

    /** Mã giới thiệu — LUÔN UPPERCASE, dùng trong link + nhập tay. */
    @Column(name = "code", nullable = false, length = 12)
    private String code;

    @Column(name = "display_name", nullable = false, length = 255)
    private String displayName;

    @Column(columnDefinition = "TEXT", name = "email")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    /** HMAC-SHA256(lowercase email) — tra cứu exact-match, NULL = row cũ chưa backfill. */
    @Column(name = "email_hash", length = 64)
    private String emailHash;

    @Column(columnDefinition = "TEXT", name = "phone")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    @Column(name = "tax_id", length = 20)
    private String taxId;

    /**
     * Tư cách pháp lý — TRỤC ĐỘC LẬP với {@link #referrerType}. Quyết định bộ
     * field pháp lý nào bắt buộc trên FE (cá nhân: CCCD/ngày sinh; tổ chức:
     * ĐKKD/người đại diện) và gợi ý mặc định {@link #withholdingPercent} lúc
     * admin tạo account. Xem {@link AffiliateEntityKind}.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "entity_kind", nullable = false, length = 20)
    @Builder.Default
    private AffiliateEntityKind entityKind = AffiliateEntityKind.INDIVIDUAL;

    // ===================== Địa chỉ (chung cho cả 2 tư cách) =====================
    @Column(columnDefinition = "TEXT", name = "address_line")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String addressLine;

    @Column(name = "ward", length = 100)
    private String ward;

    @Column(name = "district", length = 100)
    private String district;

    @Column(name = "province", length = 100)
    private String province;

    @Column(name = "country_code", length = 2)
    private String countryCode;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    // ===================== Pháp lý CÁ NHÂN (entityKind=INDIVIDUAL) =====================
    @Column(name = "id_number", length = 50)
    private String idNumber;

    @Column(name = "id_issued_date")
    private LocalDate idIssuedDate;

    @Column(name = "id_issued_place", length = 255)
    private String idIssuedPlace;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    // ===================== Pháp lý TỔ CHỨC (entityKind=ORGANIZATION) =====================
    /** Tên trên ĐKKD — khác {@link #displayName} (tên thường gọi trên UI/mail). */
    @Column(name = "legal_name", length = 255)
    private String legalName;

    @Column(name = "business_reg_no", length = 50)
    private String businessRegNo;

    @Column(name = "rep_name", length = 255)
    private String repName;

    @Column(name = "rep_title", length = 100)
    private String repTitle;

    // ===================== Ngân hàng — cột thật, chi vào ĐÚNG 1 tài khoản =====================
    // STK cá nhân KOL = PII tài chính — mã hoá at rest, không có query nào tra cứu
    // (payout đọc qua entity rồi snapshot). TEXT vì ciphertext dài hơn plaintext.
    @Column(name = "bank_name", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String bankName;

    @Column(name = "bank_account_no", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String bankAccountNo;

    @Column(name = "bank_account_holder", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String bankAccountHolder;

    @Column(name = "bank_branch", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String bankBranch;

    /** SWIFT/BIC — KOL quốc tế (SG/MY...) chuyển khoản không có sẽ không chuyển được. */
    @Column(name = "swift_code", length = 20)
    private String swiftCode;

    /**
     * % khấu trừ thuế tại nguồn trước khi chi payout — NULL = admin chưa cấu
     * hình (gợi ý mặc định: 10 cho INDIVIDUAL / 0 cho ORGANIZATION lúc tạo,
     * sửa được tuỳ hợp đồng/quốc gia). KHÔNG ảnh hưởng affiliate_commissions
     * (luôn lưu số GỘP) — chỉ trừ ở AffiliatePayout lúc gộp chi.
     */
    @Column(name = "withholding_percent", precision = 5, scale = 2)
    private BigDecimal withholdingPercent;

    /**
     * Trạng thái thẩm định hồ sơ — TÁCH KHỎI {@link #status}. status quyết
     * định được giới thiệu khách + ăn hoa hồng (không đổi); kycStatus chỉ
     * quyết định được CHI TIỀN (gate ở AdminAffiliateController#markPayoutPaid).
     * Xem {@link AffiliateKycStatus}.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "kyc_status", nullable = false, length = 20)
    @Builder.Default
    private AffiliateKycStatus kycStatus = AffiliateKycStatus.NONE;

    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private String status = "ACTIVE"; // PENDING | ACTIVE | SUSPENDED | REJECTED

    /**
     * Mật khẩu đăng nhập (BCrypt) — CHỈ dùng cho affiliate tự đăng ký (KOL,
     * referrerType=STANDALONE) đăng nhập ở moovpark.com/affiliate. NULL với
     * affiliate loại PARTNER/INVESTMENT vì họ đăng nhập bằng tài khoản tenant
     * / portal sẵn có, không cần danh tính riêng.
     */
    @Column(name = "password", length = 255)
    private String password;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "approved_by_user_id")
    private Integer approvedByUserId;

    @Column(name = "reject_reason", length = 255)
    private String rejectReason;

    /** Link kênh/MXH của KOL — admin thẩm định trước khi duyệt. */
    @Column(name = "channel_url", length = 500)
    private String channelUrl;

    /** KOL tự mô tả tệp khán giả — dữ liệu thẩm định, không dùng cho tính toán. */
    @Column(name = "audience_note", length = 500)
    private String audienceNote;

    /**
     * % giảm giá cho KHÁCH khi nhập mã của affiliate này lúc checkout (mua/
     * nâng cấp gói) — mức đàm phán riêng từng KOL (10%/5%/3%...), KHÔNG có mức
     * chung. NULL/0 = mã vẫn dùng để gắn referral bình thường, chỉ không giảm
     * giá gì. Không có trần cứng — admin tự chịu trách nhiệm khi đàm phán.
     */
    @Column(name = "customer_discount_percent", precision = 5, scale = 2)
    private BigDecimal customerDiscountPercent;

    /**
     * Hạn cuối của quyền GIẢM GIÁ (không phải hạn của mã). NULL = không hết hạn.
     *
     * <p>WHY tách khỏi {@link #status}? -> Hết hạn giảm giá KHÔNG được làm mã
     * ngừng hoạt động: attribution là vĩnh viễn và độc lập với khuyến mãi. Sau
     * mốc này mã vẫn gắn khách cho KOL, vẫn sinh hoa hồng, chỉ thôi giảm giá.</p>
     */
    @Column(name = "discount_valid_to")
    private LocalDateTime discountValidTo;

    /**
     * Trần số ĐƠN được giảm bằng mã này (NULL = không giới hạn). Đếm từ
     * invoice_subscriptions đã PAID có affiliate_discount_amount > 0.
     *
     * <p>WHY cần? -> Mã KOL lọt ra ngoài (group săn deal) trước đây là giảm giá
     * vô hạn, vĩnh viễn, cho bất kỳ ai gõ. promo_codes vốn đã có max_redemptions;
     * đây là vế còn thiếu cho phía affiliate.</p>
     */
    @Column(name = "discount_max_redemptions")
    private Integer discountMaxRedemptions;

    /**
     * % hoa hồng riêng ĐÀM PHÁN cho affiliate này — đè lên mức chung của
     * {@link AffiliateRule} cùng dòng sản phẩm. NULL/0 = ăn theo rule chung.
     *
     * <p>WHY để trên account chứ không thêm affiliateId vào affiliate_rules?
     * -> Rule là APPEND-ONLY và mô tả CHƯƠNG TRÌNH (dòng sản phẩm nào đang trả
     * hoa hồng, trả bao nhiêu kỳ). Mức riêng là điều khoản của HỢP ĐỒNG với 1
     * người → thuộc về account. Lịch sử hoa hồng vẫn bất động khi đổi mức vì
     * affiliate_commissions luôn snapshot commission_percent lúc accrue.</p>
     *
     * <p>Lưu ý: rule chung vẫn PHẢI tồn tại — nó là công tắc bật/tắt chương
     * trình và là nguồn của recurringMonths. Override chỉ thay con số %.</p>
     */
    @Column(name = "commission_percent_override", precision = 5, scale = 2)
    private BigDecimal commissionPercentOverride;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * CHỈ 'ACTIVE' mới ăn được hoa hồng. PENDING (chờ duyệt) và REJECTED cũng
     * trả false ⇒ hồ sơ tự đăng ký chưa duyệt KHÔNG gắn được khách, dù mã đã
     * sinh sẵn từ lúc đăng ký. Xem AffiliateServiceImpl.attribute().
     */
    public boolean isActive() {
        return "ACTIVE".equalsIgnoreCase(status);
    }

    /** Mã của account này có cấu hình giảm giá cho khách hay không. */
    public boolean hasCustomerDiscount() {
        return customerDiscountPercent != null && customerDiscountPercent.signum() > 0;
    }

    /**
     * Quyền giảm giá còn hiệu lực về mặt THỜI GIAN tại {@code now}.
     * Trần lượt kiểm ở service (cần đếm invoice) — xem
     * AffiliateServiceImpl.resolveCheckoutDiscount.
     */
    public boolean isDiscountWindowOpenAt(LocalDateTime now) {
        return discountValidTo == null || discountValidTo.isAfter(now);
    }

    @PrePersist
    @PreUpdate
    void syncEmailIndex() {
        var index = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (index == null) return; // context chưa lên — PiiIndexBackfill sẽ vá.
        this.emailHash = index.hash(email);
    }

}
