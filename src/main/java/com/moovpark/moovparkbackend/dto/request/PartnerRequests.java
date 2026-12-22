package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Request DTOs cho Partner module.
 * Mỗi record tương ứng 1 use-case cụ thể.
 */
public class PartnerRequests {

    /** Đăng ký tài khoản Partner / Teacher / Center. */
    public record RegisterRequest(
            @NotBlank(message = "Full name is required")
            String fullName,

            String username,

            @NotBlank @Email(message = "Valid email is required")
            String email,

            String phone,

            @NotBlank @Size(min = 8, message = "Password must be at least 8 characters")
            String password,

            @NotBlank(message = "User type must be 'partner', 'teacher', or 'center'")
            String userType,

            String planName,

            // Teacher-specific fields
            String preferredContact,
            String areaOfExpertise,
            String yearsOfExperience,
            String portfolioUrl,
            String tellUs,

            String complexModel,

            /**
             * ISO 3166-1 alpha-2 country code (e.g. "VN", "SG", "MY").
             * Determines the partner's operating currency via CurrencyResolver.
             * Nullable — legacy flows may not set this.
             */
            String country,

            /**
             * Mã đối tác giới thiệu (affiliate) — user tự nhập hoặc FE điền sẵn từ
             * cookie link giới thiệu. Nullable, chỉ có ý nghĩa với CENTER (chủ thể
             * duy nhất mua subscription). Sai/không tồn tại → âm thầm bỏ qua, KHÔNG
             * chặn đăng ký.
             */
            String referralCode,

            /**
             * "LINK" nếu referralCode còn khớp cookie click link (FE tự so sánh,
             * chưa bị user sửa tay), ngược lại "MANUAL". Null/khác "LINK" → coi là
             * MANUAL. Xem AffiliateAttributionSource — trước đây MỌI nơi hardcode
             * MANUAL nên không phân biệt được khách bấm link với khách tự gõ mã.
             */
            String referralSource,

            /** Landing đã click — chỉ có ý nghĩa khi referralSource="LINK". */
            String landingPage
    ) {}

    /** Wrapper kèm file CV cho Teacher registration. */
    public record RegisterWithFileRequest(
            RegisterRequest data,
            MultipartFile cvFile
    ) {}

    /**
     * CENTER thêm sub-partner.
     *
     * @param operatedBy người vận hành (P4.2, §11.2); null = {@code ROOT} (chi nhánh trực thuộc /
     *                   khu tự vận hành) — đúng như mọi chi nhánh tạo trước P4.2
     */
    public record AddPartnerRequest(
            @NotBlank @Email String email,
            @NotBlank String name,
            @NotBlank String phone,
            String planName,
            com.moovpark.moovparkbackend.models.enums.OperatedBy operatedBy
    ) {}

    /** Cập nhật status Partner. */
    public record UpdateStatusRequest(
            @NotBlank String status
    ) {}

    /**
     * Cập nhật thông tin profile + branding của Partner.
     *
     * WHY record một tầng (flat) thay vì nested {@code branding: {...}}?
     *   → FE đang gửi MultipartForm với 1 blob JSON duy nhất cho phần "data".
     *     Nested record khiến FE phải xử lý thêm 1 tầng serialization → tăng phức tạp
     *     mà không tạo value rõ rệt. Giữ flat, nhóm theo comment là đủ.
     *
     * WHY field nào cũng nullable?
     *   → PATCH semantics: null = "không đụng tới", empty string = "xoá giá trị".
     *     PartnerServiceImpl dùng `if (field != null)` để phân biệt 2 case.
     */
    public record UpdateProfileRequest(
            // --- Partner core ---
            String name,
            String address,
            String phone,
            String introduction,
            String avatarUrl,
            String coverUrl,
            String image,
            String country,

            // --- Brand identity ---
            String slogan,

            // --- Color palette ---
            String primaryColor,
            String secondaryColor,
            String accentColor,
            String paleColor,

            // --- Header ---
            String headerColor,
            String headerTextColor,
            Boolean headerTransparentOnHero,

            // --- Top bar (Pha D) — "" xoá text = ẩn top bar (topBarText rỗng = null ở BE) ---
            String topBarText,
            String topBarLinkLabel,
            String topBarLinkUrl,
            String topBarTone,

            // --- Footer ---
            String footerColor,
            String footerTextColor,

            // --- Body / Sections ---
            String sectionColor,
            String sectionDarkColor,
            String sectionAltColor,
            String bodyTextColor,
            String headingColor,
            String linkColor,
            String mutedTextColor,

            // --- Buttons ---
            String buttonColor,
            String buttonTextColor,
            String ctaButtonColor,
            String ctaButtonTextColor,

            // --- Typography & Shape ---
            String fontFamily,
            String headingFontFamily,
            String fontScale,
            String borderRadius,
            String logoSize,

            // --- Hero overlay ---
            String heroOverlayColor,
            Integer heroOverlayOpacity,

            // --- Hero variant (Pha B4) — "" xoa = ve "classic" ---
            String heroVariant,

            // --- Social ---
            String facebookUrl,
            String instagramUrl,
            String youtubeUrl,
            String tiktokUrl,
            String zaloUrl,
            String linkedinUrl,

            // --- Advanced ---
            String customCss,

            /**
             * Layout config (L1) — thứ tự + bật/tắt các section landing.
             * Null = không đụng (PATCH semantics); gửi mảng = ghi đè toàn bộ config.
             */
            java.util.List<com.moovpark.moovparkbackend.models.LayoutSection> layoutConfig,

            /**
             * Menu header (Pha D2/D3) — null = không đụng (PATCH semantics); gửi mảng
             * (kể cả rỗng []) = ghi đè toàn bộ menu. Rỗng ≠ null: [] xoá tuỳ biến, quay
             * về defaultNav() ở FE — muốn "xoá menu" thì tenant tự ẩn từng mục ở editor,
             * không có ý nghĩa "trang không menu" nên FE không cho gửi [].
             * Validate whitelist type + https-only url ở {@code NavConfigValidator}.
             */
            java.util.List<com.moovpark.moovparkbackend.models.NavItem> navConfig,

            /**
             * Mô hình Complex — chỉ áp dụng khi type=COMPLEX.
             * Giá trị: "STANDARD" | "FLAGSHIP" | "RESORT".
             * Null → giữ nguyên (không ghi đè).
             */
            String complexModel,

            /**
             * Template hiển thị do tenant tự chọn — tổ hợp: "STANDARD"|"RESORT"|"FLAGSHIP";
             * trung tâm: "CENTER"|"PLAYFUL".
             * Null → giữ nguyên. Empty string → xoá lựa chọn (revert về fallback theo
             * type/complexModel). Giá trị lạ (ngoài whitelist, hoặc mẫu của nhóm khác) → BE ném BusinessException.
             * Xem {@link com.moovpark.moovparkbackend.utils.TenantTemplateKeys}.
             */
            String templateKey,

            /**
             * Lang code cua noi dung nguon ma admin nhap ("vi" | "en" | "zh" | "th" | "id" | "ms").
             *
             * WHY can field nay?
             *   → Translation pipeline can biet from-lang de Azure dich dung huong.
             *     Tenant Singapore nhap tieng Anh va tenant VN nhap tieng Viet phai duoc
             *     phan biet → fanout dich sang 5 lang con lai khong tinh source.
             *   → Default null → BE/listener fallback "vi" (Moovpark home market).
             *
             * WHY khai bao 1 lan o tenant level thay vi tung field?
             *   → Tenant marketing copy thuong viet bang 1 ngon ngu nhat quan
             *     (introduction + slogan + program desc + faq cung 1 lang). Khai bao
             *     1 cho de admin khong phai chon lai mỗi field.
             */
            String sourceLang,

            /**
             * Ngon ngu tenant MUON dich noi dung sang (opt-in). Null = khong dung field nay.
             *
             * WHY de tenant tu chon?
             *   → Truoc day he thong dich sang du 6 thu tieng cho MOI tenant, du tenant do
             *     chi ban o mot thi truong. Tien Azure tra cho ban dich khong ai doc.
             *     Danh sach nay dua quyet dinh (va chi phi) ve dung nguoi so huu noi dung.
             *
             * Ngon ngu nguon luon duoc coi la bat, khong can gui len. Gia tri ngoai
             * supportedLangs bi bo qua.
             */
            java.util.List<String> translationLangs,

            /**
             * BAT = ban dich may phai qua /admin/translation-review moi hien thi.
             * Null = khong dung field nay (PATCH semantics).
             */
            Boolean requireTranslationApproval,

            /**
             * Landing copy override — Map<dottedKey, sourceText>. Key = path duoi
             * dict.standard (vd "flagship.map.heading"). Value rong/blank = xoa
             * override (revert ve default dictionary). Null = PATCH khong dung field nay.
             *
             * WHY 1 map thay vi field rieng tung section?
             *   → So section heading rat lon (~hang tram, 4 template). 1 map generic
             *     cho phep them key chi bang cach sua catalog FE, khong dong BE.
             */
            java.util.Map<String, String> landingCopy
    ) {}

    /**
     * Draft (B1) — sửa layoutConfig/landingCopy KHÔNG apply lên trang thật ngay.
     * PATCH semantics: null = không đụng field draft đó. Publish qua endpoint
     * riêng (POST .../draft/publish) mới copy sang cột live.
     *
     * WHY 1 record riêng thay vì tái dùng UpdateProfileRequest?
     *   → Semantics khác hẳn: UpdateProfileRequest ghi THẲNG lên live. Gộp chung
     *     1 record dễ nhầm field nào đi draft field nào đi live khi đọc code gọi.
     */
    public record UpdateTenantDraftRequest(
            java.util.List<com.moovpark.moovparkbackend.models.LayoutSection> layoutConfig,
            java.util.Map<String, String> landingCopy,
            /** Menu header (Pha D4) — validate qua NavConfigValidator lúc publish, không lúc save draft. */
            java.util.List<com.moovpark.moovparkbackend.models.NavItem> navConfig,
            /** Khối tự do (Pha C1) — validate qua ContentBlockValidator lúc publish, không lúc save draft. */
            java.util.Map<String, com.moovpark.moovparkbackend.models.ContentBlock> contentBlocks,
            /** Page configs (Lát 04) — Map&lt;pageKey, danh sách LayoutSection&gt;, mirror layoutConfig cho từng trang con. */
            java.util.Map<String, java.util.List<com.moovpark.moovparkbackend.models.LayoutSection>> pageConfigs,
            com.moovpark.moovparkbackend.models.TenantTemplateDraft template
    ) {}

    /**
     * Ghi LIVE nội dung 3 trang pháp lý — KHÔNG đi qua draft (màn soạn nằm ở
     * tenant-content, không có DraftStatusBar). Validate ngay khi ghi.
     */
    public record UpdateLegalPagesRequest(
            java.util.Map<String, com.moovpark.moovparkbackend.models.LegalDoc> legalPages
    ) {}

    /**
     * Branch delegation (Phase 2): root cập nhật tập capability uỷ quyền cho 1 zone.
     * capabilities null/rỗng = thu hồi hết quyền tự quản của chi nhánh đó.
     */
    public record UpdateDelegatedCapabilitiesRequest(
            java.util.List<com.moovpark.moovparkbackend.models.enums.DelegatedCapability> capabilities
    ) {}

    /**
     * P3 (§10): root dat % hoa hong noi bo cho 1 chi nhanh con.
     *
     * @param commissionPercent 0..100 (7.50 = 7,5%). Bat buoc — de trong khong co nghia
     *                          "giu nguyen" ma la thieu du lieu, service se tu choi.
     */
    public record UpdateBranchCommissionRequest(
            @jakarta.validation.constraints.NotNull
            @jakarta.validation.constraints.DecimalMin("0")
            @jakarta.validation.constraints.DecimalMax("100")
            java.math.BigDecimal commissionPercent
    ) {}

    /**
     * P4.2 (§11.2): root đổi người vận hành của 1 chi nhánh/khu con. Bắt buộc — thiếu giá trị
     * không có nghĩa "giữ nguyên".
     */
    public record UpdateBranchOperatorRequest(
            @jakarta.validation.constraints.NotNull
            com.moovpark.moovparkbackend.models.enums.OperatedBy operatedBy
    ) {}

    /** Branch map: root dat toa do dia ly cho 1 chi nhanh con. */
    public record UpdateBranchGeoRequest(
            Double latitude,
            Double longitude,
            String mapAddress,
            String province,
            String district
    ) {}
}
