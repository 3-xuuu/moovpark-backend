package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import jakarta.persistence.*;
import lombok.*;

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
}
