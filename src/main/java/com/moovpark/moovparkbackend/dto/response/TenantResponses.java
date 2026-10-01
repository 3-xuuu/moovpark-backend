package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.dto.response.TenantMapResponses.TenantMapBrief;

import java.util.List;
import java.util.Map;

/**
 * Response DTOs cho Public Tenant API (subdomain landing pages).
 *
 * WHY tách riêng khỏi PartnerResponses?
 *   → Public endpoint không được leak trạng thái nội bộ (status, trial, planName...).
 *     Chỉ expose các field phục vụ marketing/hiển thị cho visitor.
 *
 * WHY gom toàn bộ branding vào record lồng {@link BrandingTheme}?
 *   → Số field branding đang tăng (20+). Nếu flatten tiếp sẽ khiến
 *     {@code PublicTenantResponse} + {@code TenantAdminInfo} phình to, rất khó đọc
 *     và dễ lệch nhau khi thêm field mới. Gom theme thành 1 record:
 *     1. Đổi BE 1 chỗ, cả 2 DTO cùng có field mới.
 *     2. FE có type {@code BrandingTheme} dùng chung.
 *     3. Template FE chỉ cần quan tâm {@code tenant.theme} → giảm prop-drilling.
 */
public class TenantResponses {

    /**
     * Gói toàn bộ branding theme của tenant — 1 object duy nhất được nhúng vào
     * cả {@link PublicTenantResponse} và {@link TenantAdminInfo}.
     *
     * <p>WHY mọi field đều nullable?
     *   → Tenant mới chưa tuỳ biến thì null → FE fallback về default palette.
     *     Tránh BE phải chọn default giúp — FE giữ quyền quyết định "what looks
     *     good" cho mỗi template (Standard vs Resort có default khác nhau).
     */
    public record BrandingTheme(
            // Identity
            String slogan,

            // Color palette
            String primaryColor,
            String secondaryColor,
            String accentColor,
            String paleColor,

            // Header
            String headerColor,
            String headerTextColor,
            Boolean headerTransparentOnHero,

            // Footer
            String footerColor,
            String footerTextColor,

            // Body / Sections
            String sectionColor,
            String sectionDarkColor,
            String sectionAltColor,
            String bodyTextColor,
            String headingColor,
            String linkColor,
            String mutedTextColor,

            // Buttons
            String buttonColor,
            String buttonTextColor,
            String ctaButtonColor,
            String ctaButtonTextColor,

            // Typography & Shape
            String fontFamily,
            String headingFontFamily,
            String fontScale,
            String borderRadius,
            String logoSize,

            // Hero overlay
            String heroOverlayColor,
            Integer heroOverlayOpacity,

            // Social
            String facebookUrl,
            String instagramUrl,
            String youtubeUrl,
            String tiktokUrl,
            String zaloUrl,
            String linkedinUrl,

            // Advanced
            String customCss,

            // Layout (L1) — thu tu + bat/tat section. Null = thu tu mac dinh template.
            java.util.List<com.moovpark.moovparkbackend.models.LayoutSection> layoutConfig,

            // Top bar (Pha D) — null topBarText = khong hien top bar.
            String topBarText,
            String topBarLinkLabel,
            String topBarLinkUrl,
            String topBarTone,

            // Nav config (Pha D2/D3) — null = FE tu sinh nav mac dinh (defaultNav()).
            java.util.List<com.moovpark.moovparkbackend.models.NavItem> navConfig,

            // Content blocks (Pha C1) — khoi tu do, vi tri quyet dinh boi key
            // "block:<id>" trong layoutConfig o tren, KHONG phai thu tu Map nay.
            Map<String, com.moovpark.moovparkbackend.models.ContentBlock> contentBlocks,

            // Hero variant (Pha B4) — null = "classic". Hero khong nam trong
            // layoutConfig (khung co dinh) nen la field rieng, KHONG phai 1 key
            // trong mang section.
            String heroVariant,

            // Page configs (Lat 04) — Map<pageKey, danh sach LayoutSection cua
            // trang do>. Mirror layoutConfig nhung cho tung trang con (/faq,
            // /teachers, /gallery, /reviews, /schedule, ...) thay vi chi trang
            // chu. NULL hoac thieu key = trang do dung mac dinh cua template.
            Map<String, java.util.List<com.moovpark.moovparkbackend.models.LayoutSection>> pageConfigs,

            // Legal pages — Map<pageKey, LegalDoc> voi pageKey in (privacy, refund,
            // terms), DA localize theo targetLang. NULL hoac thieu key = trang do
            // dung noi dung mac dinh cua dictionary (hanh vi truoc khi co cot nay).
            Map<String, com.moovpark.moovparkbackend.models.LegalDoc> legalPages
    ) {}

    /**
     * Response cho /api/public/tenants/{slug}.
     *
     * WHY unify {@code subPartners} cho cả CENTER và COMPLEX?
     *   → Cả 2 đều là "tenant root" có con trực thuộc:
     *     - CENTER: subPartners = chuỗi trung tâm nhượng quyền
     *     - COMPLEX: subPartners = các Zone
     *     Dùng 1 schema giúp FE render chung layout directory, khác nhau chỉ ở label.
     */
    public record PublicTenantResponse(
            Integer id,
            String slug,
            String type,          // "CENTER" | "COMPLEX"
            String name,
            String introduction,
            String avatarUrl,
            String coverUrl,
            String email,
            String phone,
            String address,
            /** Toàn bộ branding gom vào 1 object — FE đọc qua {@code tenant.theme}. */
            BrandingTheme theme,
            /** CENTER: danh sách partner con. COMPLEX: danh sách zone. */
            List<SubPartnerBrief> subPartners,
            /** Chỉ populate khi type = COMPLEX: "STANDARD" | "FLAGSHIP" | "RESORT". */
            String complexModel,
            List<PublicEventBrief> events,
            List<SignatureProgramBrief> signaturePrograms,
            List<TicketBrief> tickets,
            List<PublicTeacherResponse> teachers,
            /**
             * Map config cho COMPLEX tenant (Flagship template render section #map).
             * Null khi: partner chua upload, mode=NONE, hoac type != COMPLEX.
             * FE fallback ve scene 3D auto-generated khi null.
             */
            TenantMapBrief map,
            /**
             * Landing copy override da localize theo target lang. Key = dotted path
             * duoi dict.standard (vd "flagship.map.heading"). Rong khi tenant chua
             * override gi → FE dung default dictionary.
             */
            Map<String, String> landingCopy,
            /**
             * Ngon ngu tenant that su bat — bo chuyen ngon ngu tren trang public CHI hien
             * cac ma nay.
             *
             * <p>WHY khong de FE liet ke cung 8 ngon ngu nhu truoc? Vi tenant chi tra tien
             * dich sang vai thu tieng; hien du 8 nut se dan khach vao ban dich khong ton
             * tai va roi ve ngon ngu goc — trong nhu loi. Luon chua it nhat ngon ngu nguon.</p>
             */
            List<String> enabledLangs,
            /**
             * Gói học phí bật "Hiện trên website" (V17) — chỉ cây CENTER; COMPLEX rỗng (tổ hợp rao
             * vé qua {@code tickets}). Mục "Học phí" của website trung tâm đọc từ đây.
             */
            List<PublicTuitionPlan> tuitionPlans
    ) {}

    /**
     * Một gói học phí công khai (V17). {@code amount} = giá trọn gói, hoặc giá/buổi × số buổi khi
     * gói tính theo buổi có số buổi cố định; null khi số buổi theo lớp (website hiện giá/buổi).
     */
    public record PublicTuitionPlan(
            Integer id,
            String name,
            Integer branchId,
            String branchName,
            String chargeType,
            Integer sessions,
            java.math.BigDecimal pricePerSession,
            java.math.BigDecimal amount,
            String currency
    ) {}

    /**
     * Ticket brief for landing page display.
     */
    public record TicketBrief(
            Integer id,
            String name,
            int passType,
            double price,
            String currency,
            List<String> features,
            boolean isFeatured
    ) {}

    /**
     * Sub-partner brief — dùng chung cho sub-partner của CENTER và zone của COMPLEX.
     *
     * WHY có courseCount + teacherCount?
     *   → Directory card cần hiển thị quy mô. Không cần load detail — count là đủ.
     */
    public record SubPartnerBrief(
            Integer id,
            String slug,           // Null nếu không có subdomain riêng (mặc định với Zone)
            String name,
            String introduction,
            String avatarUrl,
            String coverUrl,
            String address,
            String phone,
            String email,
            int courseCount,
            int teacherCount,
            List<SignatureProgramBrief> programs,
            // Geo cho bản đồ chi nhánh (CENTER franchise). Null nếu chưa đặt vị trí.
            Double latitude,
            Double longitude,
            String province,
            String district,
            String mapAddress
    ) {}

    /**
     * Brief version của AcademicProgram cho landing pages.
     */
    public record SignatureProgramBrief(
            Integer id,
            String name,
            String shortDesc,
            String icon,
            String image,
            String themeColor,
            Integer displayOrder,
            List<String> gallery
    ) {}

    /**
     * Response cho admin khi xem subdomain info của mình.
     */
    public record TenantAdminInfo(
            Integer id,
            String slug,
            String subdomainUrl,    // Ví dụ: https://kidsmoov.moovpark.com
            String type,
            String name,
            String introduction,
            String avatarUrl,
            String coverUrl,
            /** Toàn bộ branding — shared schema với PublicTenantResponse. */
            BrandingTheme theme,
            int subPartnerCount,
            boolean tenantActive,   // slug != null && status = ACTIVATE
            boolean isTrial,
            /**
             * Template ĐANG hiển thị — đã resolve qua TenantServiceImpl.resolveTemplateModel()
             * (ưu tiên TenantSetting.templateKey nếu tenant tự chọn, else fallback theo
             * type/Partner.complexModel). KHÔNG phải Partner.complexModel thô.
             */
            String complexModel,
            /** Lang code cua noi dung nguon — admin form pre-fill dropdown. Null → "vi". */
            String sourceLang,
            /**
             * Ngon ngu tenant bat de dich noi dung sang (ke ca ngon ngu nguon) — admin form
             * pre-fill danh sach tick. Luon co gia tri (resolve qua TenantLanguageService).
             */
            List<String> translationLangs,
            /** BAT = ban dich may phai duyet o /admin/translation-review moi hien thi. */
            boolean requireTranslationApproval,
            /**
             * ISO 3166-1 alpha-2 country code (e.g. "VN", "SG").
             * FE dùng để:
             *   1. Derive currency hiển thị (VN→VND, SG→SGD) qua country.utils
             *   2. Xác định payment gateway (VN→VNPay, others→Stripe)
             *   3. Lock currency input trong Pricing Editor (readonly)
             */
            String country,
            /**
             * Landing copy override RAW (source lang) — admin form pre-fill. Key =
             * dotted path duoi dict.standard. Rong khi chua override gi.
             */
            Map<String, String> landingCopy,
            /**
             * Draft (B1) đang chờ xuất bản — NULL = không có thay đổi chưa publish.
             * Editor dùng để: (1) rehydrate đúng state khi mở lại trang (không mất
             * nháp giữa chừng), (2) hiện banner "bạn có thay đổi chưa xuất bản".
             */
            TenantDraftInfo draft
    ) {}

    /**
     * Draft đang chờ xuất bản (B1). NULL field bên trong = field đó không có
     * draft riêng (đang dùng bản live). Mirror BE TenantSetting.*Draft columns.
     */
    public record TenantDraftInfo(
            List<com.moovpark.moovparkbackend.models.LayoutSection> layoutConfig,
            Map<String, String> landingCopy,
            /** Menu header draft (Pha D4). Null = đang dùng bản live. */
            List<com.moovpark.moovparkbackend.models.NavItem> navConfig,
            /** Khối tự do draft (Pha C1). Null = đang dùng bản live. */
            Map<String, com.moovpark.moovparkbackend.models.ContentBlock> contentBlocks,
            /** Page configs draft (Lát 04). Null = đang dùng bản live. */
            Map<String, List<com.moovpark.moovparkbackend.models.LayoutSection>> pageConfigs,
            com.moovpark.moovparkbackend.models.TenantTemplateDraft template,
            /** ISO-8601, null nếu chưa từng lưu draft. */
            String updatedAt
    ) {}

    /**
     * Response cho check-slug endpoint — UI live feedback khi user go.
     *
     * WHY co field {@code suggestion}?
     *   -> Khi {@code available=false} vi unique conflict, BE goi y 1 slug khac
     *      (vd "kidsmoov" -> "kidsmoov-2") -> giam friction cho user.
     *      Khi unavailable vi format/reserved, suggestion = null (FE phai sua).
     */
    public record SlugCheckResponse(
            boolean available,
            /** Lý do khong available (validation msg). Null khi available=true. */
            String reason,
            /** Slug duoc goi y khi conflict. Null neu khong co/khong ap dung. */
            String suggestion
    ) {}

    // ==========================================
    // PUBLIC CATALOG — courses + teachers cho visitor
    // ==========================================

    public record PublicProgramResponse(
            Integer id,
            String name,
            String description,
            String imageUrl,
            List<PublicCourseResponse> courses,
            // Partner so huu program — FE nhom/loc theo chi nhanh (CENTER franchise).
            Integer partnerId
    ) {}

    public record PublicCourseResponse(
            Integer id,
            String title,
            String level,
            Integer totalLessons,
            String imageUrl,
            List<String> gallery,
            String introduction,
            Map<String, List<String>> extraFields,
            // Danh sach buoi hoc (lesson) cua course — hien trong modal chi tiet.
            List<PublicLessonBrief> lessons
    ) {}

    public record PublicLessonBrief(
            Integer id,
            String title
    ) {}

    public record PublicTeacherResponse(
            Integer id,
            String fullName,
            String avatar,
            String degree,
            String areaOfExpertise,
            String yearsOfExperience,
            boolean showOnWeb
    ) {}

    /**
     * Aggregated payload cho landing page — gop tenant + programs + teachers vao 1 response.
     *
     * WHY?
     *   → Truoc day FE phai goi 3 endpoint song song (tenant, courses, teachers) → 3 RTT
     *     cross-region (Vercel sin1 ↔ EC2 ap-southeast-1) ≈ 300-600ms latency thua.
     *     Voi BFF pattern, gom 1 endpoint → 1 RTT, BE tu chay 3 truy van trong cung 1
     *     transaction read-only → giam connection pool churn, tan dung warm Hibernate cache.
     *
     * WHY khong embed trong PublicTenantResponse luon?
     *   → Tach biet concern: PublicTenantResponse phuc vu nhieu use-case (vd: header
     *     branding-only fetch). Aggregated response chi cho landing page top-level.
     */
    public record PublicLandingResponse(
            PublicTenantResponse tenant,
            List<PublicProgramResponse> programs,
            List<PublicTeacherResponse> teachers
    ) {}

    public record PublicEventBrief(
            Integer id,
            String title,
            String description,
            String coverImage,
            String tag,
            String startDate,
            String endDate,
            String location,
            String ctaText,
            String ctaPhone,
            /** null = unlimited capacity (free event / open house). */
            Integer capacity,
            /** So nguoi da CONFIRMED — FE dung de tinh remaining + isFull. */
            Integer currentBookings,
            /** Derived tu Event.isFull() — FE disable CTA khi true. */
            Boolean full
    ) {}

    /**
     * Trạng thái hiển thị website công khai của 1 slug.
     *
     * <p>WHY endpoint riêng thay vì nhét vào PublicTenantResponse: khi website tạm
     * ngưng, các endpoint dữ liệu (tenant/landing/courses...) vẫn phải 404 để không
     * lộ nội dung, nhưng visitor cần một trang "tạm ngưng" có tên + logo thay vì 404
     * trần. Tách ra thì [slug]/layout.tsx hỏi 1 lần cho MỌI trang con.</p>
     *
     * <p>CHỈ mang field hiển thị công khai — không lộ lý do (hết hạn add-on / hết gói)
     * hay tên gói cho người ngoài.</p>
     *
     * @param status {@code ACTIVE} | {@code SUSPENDED}
     */
    public record PublicTenantAvailability(
            String status,
            String name,
            String avatarUrl
    ) {
        public static final String ACTIVE = "ACTIVE";
        public static final String SUSPENDED = "SUSPENDED";
    }
}
