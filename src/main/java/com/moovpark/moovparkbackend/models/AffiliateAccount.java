package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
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

    @Column(name = "email", length = 100)
    private String email;

    @Column(name = "phone", length = 15)
    private String phone;

    /** Snapshot JSON thông tin ngân hàng nhận chi — mirror Partner.bankAccounts. */
    @Column(name = "bank_info", columnDefinition = "TEXT")
    private String bankInfo;

    @Column(name = "tax_id", length = 20)
    private String taxId;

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
}
