package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

/**
 * TenantSetting â€” báº£ng chá»©a toÃ n bá»™ thÃ´ng sá»‘ branding/theme mÃ  Partner (CENTER/COMPLEX)
 * Ä‘Æ°á»£c phÃ©p tuá»³ biáº¿n cho landing page cá»§a mÃ¬nh.
 *
 * WHY tÃ¡ch sang entity riÃªng thay vÃ¬ nhÃ©t vÃ o Partner?
 *   â†’ Partner lÃ  "core business entity" (identity, plan, status, owner). Branding
 *     lÃ  concern marketing, thay Ä‘á»•i thÆ°á»ng xuyÃªn â†’ isolate Ä‘á»ƒ trÃ¡nh "God Entity".
 *   â†’ 1 Partner â†” 1 TenantSetting (OneToOne) qua partner_id.
 *
 * WHY má»i field Ä‘á»u nullable + default rá»—ng?
 *   â†’ Partner má»›i Ä‘Äƒng kÃ½ chÆ°a set gÃ¬ â†’ template FE sáº½ fallback vá» default colours.
 *     TrÃ¡nh NOT NULL constraint khiáº¿n flow táº¡o Partner pháº£i bÆ¡m dummy values.
 */
@Entity
@Table(name = "tenant_settings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantSetting extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    // ==========================================
    // BRAND IDENTITY
    // ==========================================

    @Column(columnDefinition = "VARCHAR(255)")
    private String slogan;

    /**
     * I18n cache cho slogan â€” JSON {"en":"...","zh":"...",...}. Source = field {@code slogan}.
     * WHY: xem Partner.introductionI18n â€” cung pattern.
     */
    @Column(name = "slogan_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> sloganI18n;

    // ==========================================
    // COLOR PALETTE (3 mÃ u chá»§ Ä‘áº¡o cho toÃ n theme)
    // ==========================================

    /** MÃ u thÆ°Æ¡ng hiá»‡u chÃ­nh â€” dÃ¹ng cho link, nÃºt primary, icon accent. */
    @Column(name = "primary_color", length = 20)
    private String primaryColor;

    /** MÃ u phá»¥ â€” thÆ°á»ng dÃ¹ng cho subtle accent, icons nhá», badge. */
    @Column(name = "secondary_color", length = 20)
    private String secondaryColor;

    /** MÃ u nháº¥n (CTA accent) â€” thÆ°á»ng lÃ  mÃ u áº¥m cho nÃºt quan trá»ng nháº¥t. */
    @Column(name = "accent_color", length = 20)
    private String accentColor;

    /**
     * Mau nhat (border/nen phu, "pale") - dung cho tint nhe nhu border/badge/
     * placeholder chua co du lieu, KHONG phai low-opacity cua 3 mau tren (B5
     * token-hoa xac nhan #b0d6f7 mac dinh cua Standard khong the tao bang
     * color-mix() tu primary/secondary/accent o bat ky ty le nao - mau rieng
     * that su, xem docs/TENANT_TEMPLATE_BUILDER_PLAN.md B5).
     */
    @Column(name = "pale_color", length = 20)
    private String paleColor;

    // ==========================================
    // HEADER
    // ==========================================

    @Column(name = "header_color", length = 20)
    private String headerColor;

    @Column(name = "header_text_color", length = 20)
    private String headerTextColor;

    /**
     * Header overlay behavior trÃªn hero.
     * true: transparent header (overlay hero).
     * false: solid header.
     */
    @Column(name = "header_transparent_on_hero")
    private Boolean headerTransparentOnHero;

    // ==========================================
    // TOP BAR (dải thông báo trên đầu trang, Pha D) — mirror slogan/sloganI18n.
    // NULL topBarText = không hiện top bar (mặc định).
    // ==========================================

    @Column(name = "top_bar_text", length = 200)
    private String topBarText;

    @Column(name = "top_bar_text_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> topBarTextI18n;

    /** Nhãn nút/link trong top bar (vd "Xem ngay"). Null = không hiện link, chỉ có text. */
    @Column(name = "top_bar_link_label", length = 60)
    private String topBarLinkLabel;

    @Column(name = "top_bar_link_label_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> topBarLinkLabelI18n;

    /** URL đích — KHÔNG dịch (token kỹ thuật, giống pattern key ".icon"). */
    @Column(name = "top_bar_link_url", length = 500)
    private String topBarLinkUrl;

    /** "info" | "warning" | "promo" — KHÔNG dịch. Null → FE mặc định "info". */
    @Column(name = "top_bar_tone", length = 20)
    private String topBarTone;

    // ==========================================
    // FOOTER
    // ==========================================

    @Column(name = "footer_color", length = 20)
    private String footerColor;

    @Column(name = "footer_text_color", length = 20)
    private String footerTextColor;

    // ==========================================
    // BODY / SECTIONS (default text appearance)
    // ==========================================

    @Column(name = "section_color", length = 20)
    private String sectionColor;

    /** Nen section toi (dark rows, footer-adjacent) — doc boi ca 4 theme mapper FE. */
    @Column(name = "section_dark_color", length = 20)
    private String sectionDarkColor;

    /** Nen section luan phien (alt rows) — doc boi ca 4 theme mapper FE. */
    @Column(name = "section_alt_color", length = 20)
    private String sectionAltColor;

    @Column(name = "body_text_color", length = 20)
    private String bodyTextColor;

    @Column(name = "heading_color", length = 20)
    private String headingColor;

    @Column(name = "link_color", length = 20)
    private String linkColor;

    @Column(name = "muted_text_color", length = 20)
    private String mutedTextColor;

    // ==========================================
    // BUTTONS
    // ==========================================

    /** NÃºt Primary (vÃ­ dá»¥: "View All", "Learn More"). */
    @Column(name = "button_color", length = 20)
    private String buttonColor;

    @Column(name = "button_text_color", length = 20)
    private String buttonTextColor;

    /** NÃºt CTA chÃ­nh (vÃ­ dá»¥: "Book Now", "Buy Ticket"). */
    @Column(name = "cta_button_color", length = 20)
    private String ctaButtonColor;

    @Column(name = "cta_button_text_color", length = 20)
    private String ctaButtonTextColor;

    // ==========================================
    // TYPOGRAPHY & SHAPE
    // ==========================================

    /** Font chá»¯ body (utility-class tÃªn: font-sans / font-serif / font-mono / font-display). */
    @Column(name = "font_family", length = 100)
    private String fontFamily;

    /** Font chá»¯ heading â€” cho phÃ©p phÃ¢n tÃ¡ch heading vs body typography. */
    @Column(name = "heading_font_family", length = 100)
    private String headingFontFamily;

    /** Scale font-size tá»•ng thá»ƒ: "sm" | "md" | "lg". */
    @Column(name = "font_scale", length = 10)
    private String fontScale;

    /** Tailwind border-radius utility: rounded-none / rounded-md / rounded-xl / rounded-3xl. */
    @Column(name = "border_radius", length = 50)
    private String borderRadius;

    /** KÃ­ch thÆ°á»›c logo á»Ÿ header: "sm" | "md" | "lg". */
    @Column(name = "logo_size", length = 10)
    private String logoSize;

    // ==========================================
    // HERO OVERLAY (dÃ nh riÃªng cho section Hero cÃ³ cover áº£nh/video)
    // ==========================================

    @Column(name = "hero_overlay_color", length = 20)
    private String heroOverlayColor;

    /** 0-100 â€” pháº§n trÄƒm Ä‘á»™ má» overlay Ä‘Ã¨ lÃªn cover. */
    @Column(name = "hero_overlay_opacity")
    private Integer heroOverlayOpacity;

    /**
     * Bien the layout Hero (Pha B4). NULL = "classic" (hien tai). Hero khong
     * nam trong layoutConfig (khung co dinh, khong cho an/doi cho) nen dung
     * 1 field rieng thay vi nhet vao options cua 1 LayoutSection khong ton tai.
     */
    @Column(name = "hero_variant", length = 20)
    private String heroVariant;

    // ==========================================
    // SOCIAL
    // ==========================================

    @Column(name = "facebook_url", length = 255)
    private String facebookUrl;

    @Column(name = "instagram_url", length = 255)
    private String instagramUrl;

    @Column(name = "youtube_url", length = 255)
    private String youtubeUrl;

    @Column(name = "tiktok_url", length = 255)
    private String tiktokUrl;

    @Column(name = "zalo_url", length = 255)
    private String zaloUrl;

    @Column(name = "linkedin_url", length = 255)
    private String linkedinUrl;

    // ==========================================
    // TEMPLATE SELECTION (tách khỏi Partner.type/complexModel)
    // ==========================================

    /**
     * Template hiển thị do TENANT tự chọn — tổ hợp: "STANDARD" | "RESORT" | "FLAGSHIP";
     * trung tâm: "CENTER" | "PLAYFUL" (xem {@code TenantTemplateKeys}).
     * NULL = chưa tự chọn → {@code TenantServiceImpl.resolveTemplateModel()} fallback về
     * logic cũ (type=CENTER → "CENTER"; COMPLEX → complexModel).
     *
     * WHY String tự do (không phải enum)?
     *   → Danh sách hợp lệ sẽ mở rộng khi thêm template mới. Validate whitelist ở
     *     {@code PartnerServiceImpl} (entrypoint ghi duy nhất) thay vì CHECK constraint DB
     *     — thêm template mới không cần migration đổi constraint.
     */
    @Column(name = "template_key", length = 32)
    private String templateKey;

    // ==========================================
    // ADVANCED (escape hatch cho power user)
    // ==========================================

    /** Custom CSS block — được inject vào {@code <style>} ở landing page. */
    @Column(name = "custom_css", columnDefinition = "TEXT")
    private String customCss;

    /**
     * Layout config (L1) — thứ tự + bật/tắt các section landing.
     * NULL = chưa tuỳ biến → FE dùng thứ tự mặc định của template.
     *
     * WHY @JdbcTypeCode JSON: mirror Partner.bankAccounts — list nhỏ, cùng lifecycle,
     * không query độc lập → JSON column tránh bảng phụ + JOIN.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "layout_config", columnDefinition = "TEXT")
    private java.util.List<LayoutSection> layoutConfig;

    // ==========================================
    // PAGE CONFIGS (Lat 04) — bat/tat + sap xep section cua TUNG TRANG CON
    // ==========================================

    /**
     * Page configs — mirror layoutConfig nhung cho 16 trang con (/faq,
     * /teachers, /gallery, /reviews, /schedule, ...) thay vi chi trang chu.
     * Map&lt;pageKey, danh sach LayoutSection cua trang do&gt;. NULL hoac
     * thieu key = trang do dung mac dinh cua template (FE tu tinh, xem
     * PAGE_DEFAULTS trong tenant-layout.ts). Khong co cot i18n rieng — xem
     * WHY trong migration V20260818_01.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "page_configs", columnDefinition = "TEXT")
    private java.util.Map<String, java.util.List<LayoutSection>> pageConfigs;

    // ==========================================
    // NAV CONFIG (Pha D2/D3) — menu header tuy bien
    // ==========================================

    /**
     * Menu header do TENANT tu chinh. NULL = chua tuy bien → FE tu sinh nav mac dinh
     * qua {@code libs/tenant-nav.ts defaultNav()} (giu nguyen link/label/thu tu dang
     * hardcode hom nay trong 4 header — xem TENANT_TEMPLATE_BUILDER_PLAN §D2).
     *
     * WHY List<NavItem> JSON: mirror layoutConfig — list dong, cung lifecycle,
     * khong query doc lap.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "nav_config", columnDefinition = "TEXT")
    private java.util.List<NavItem> navConfig;

    /**
     * i18n cache cho nav_config — Map<"<navItemId>.label", Map<lang,text>>. Source =
     * field {@code navConfig}. Mirror {@code landingCopyI18n} — composite key vi so
     * luong nav item dong (khong the 1 cot/key).
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "nav_config_i18n", columnDefinition = "TEXT")
    private java.util.Map<String, java.util.Map<String, String>> navConfigI18n;

    // ==========================================
    // CONTENT BLOCKS (Pha C1) — khoi tu do chen giua cac section gan du lieu
    // ==========================================

    /**
     * Khoi tu do (richtext/image/spacer) — Map&lt;blockId, ContentBlock&gt;. Vi tri
     * trong landing quyet dinh boi key {@code "block:<id>"} chen vao {@code layoutConfig}
     * (KHONG phai thu tu trong map nay) — mirror cach AboutBlock dung array-order,
     * nhung o day layoutConfig da san co co che thu tu nen tai dung thay vi tu tao
     * array thu 2 phai dong bo tay voi mang dau tien.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "content_blocks", columnDefinition = "TEXT")
    private java.util.Map<String, ContentBlock> contentBlocks;

    /**
     * i18n cache cho content_blocks — Map&lt;"<blockId>.<field>", Map&lt;lang,text&gt;&gt;.
     * Mirror navConfigI18n/landingCopyI18n.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "content_blocks_i18n", columnDefinition = "TEXT")
    private java.util.Map<String, java.util.Map<String, String>> contentBlocksI18n;

    // ==========================================
    // LEGAL PAGES (noi dung /privacy /refund /terms do CHINH tenant soan)
    // ==========================================

    /**
     * Map&lt;pageKey, LegalDoc&gt; voi pageKey ∈ {privacy, refund, terms}.
     * NULL hoac thieu key → FE fallback ve dictionary tinh (hanh vi cu, khong doi).
     *
     * <p>WHY can cot nay: truoc do 3 trang phap ly doc tu dictionary TINH phia FE
     * nen MOI tenant hien cung mot ban chinh sach — voi van ban phap ly thi do la
     * trang cua tenant A dang cong bo cam ket cua tenant B.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "legal_pages", columnDefinition = "TEXT")
    private java.util.Map<String, LegalDoc> legalPages;

    /**
     * i18n cache cho legal_pages — Map&lt;pageKey, Map&lt;"<compositeKey>|<lang>", text&gt;&gt;
     * bi LAM PHANG thanh Map&lt;"<pageKey>.<compositeKey>", Map&lt;lang, text&gt;&gt; de dung
     * chung ĐÚNG shape voi contentBlocksI18n/navConfigI18n (TranslationListener chi
     * biet 1 shape duy nhat: fieldName → Map&lt;lang,text&gt;).
     *
     * <p>KHONG co cot draft cho legal_pages — man soan nam o tenant-content (khong co
     * DraftStatusBar), ghi LIVE ngay qua {@code PUT /api/partner/legal-pages}. Xem
     * comment trong migration V20260903_01.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "legal_pages_i18n", columnDefinition = "TEXT")
    private java.util.Map<String, java.util.Map<String, String>> legalPagesI18n;

    // ==========================================
    // LANDING COPY OVERRIDE (text section header/intro do tenant tu chinh)
    // ==========================================

    /**
     * Source override text theo sourceLang cua tenant. Key = dotted path duoi
     * dict.standard (vd "flagship.map.heading"). NULL/khong co key → FE dung
     * default cua dictionary.
     *
     * WHY tach source khoi i18n cache?
     *   → Admin sua o sourceLang. Diff source de biet key nao thay doi → chi dich
     *     lai key do (tiet kiem Azure quota). i18n la cache derive tu source.
     */
    @Column(name = "landing_copy", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> landingCopy;

    /**
     * i18n cache cho landing copy — Map<dottedKey, Map<lang, text>>. Source =
     * field {@code landingCopy}. Fill boi TranslationListener (Azure fanout).
     *
     * WHY nested map (khong 1 cot/key nhu slogan_i18n)?
     *   → So key dong (catalog FE quyet dinh), khong the khai bao 1 cot moi cho moi
     *     section heading. 1 cot JSON nested giu generic — them key chi can sua catalog FE.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "landing_copy_i18n", columnDefinition = "TEXT")
    private java.util.Map<String, java.util.Map<String, String>> landingCopyI18n;

    // ==========================================
    // DRAFT (B1) — sua khong dung len live, "Xuat ban" moi apply
    // ==========================================

    /**
     * Draft cua layoutConfig — mirror kieu du lieu voi cot live. NULL = khong co
     * draft dang cho (da xuat ban het hoac chua tung sua). Editor autosave vao
     * day; publishDraft() copy sang layoutConfig roi null field nay.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "layout_config_draft", columnDefinition = "TEXT")
    private java.util.List<LayoutSection> layoutConfigDraft;

    /**
     * Template va bang mau mac dinh dang cho xuat ban. Luu chung trong mot JSON
     * document de preview/publish/discard nguyen tu, khong lam doi trang live som.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "template_draft", columnDefinition = "TEXT")
    private TenantTemplateDraft templateDraft;

    /**
     * Draft cua pageConfigs (Lat 04) — mirror layoutConfigDraft. NULL = khong
     * co draft dang cho.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "page_configs_draft", columnDefinition = "TEXT")
    private java.util.Map<String, java.util.List<LayoutSection>> pageConfigsDraft;

    /**
     * Draft cua navConfig (Pha D4) — mirror layoutConfigDraft. NULL = khong co draft
     * dang cho (dang dung ban live). Validate qua NavConfigValidator luc publishDraft(),
     * KHONG luc saveDraft() — cho phep luu trang thai dang do (co the tam thoi invalid,
     * vd item moi keo ra chua dat target) ma khong bi chan giua chung.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "nav_config_draft", columnDefinition = "TEXT")
    private java.util.List<NavItem> navConfigDraft;

    /**
     * Draft cua contentBlocks (Pha C1) — mirror layoutConfigDraft/navConfigDraft.
     * NULL = khong co draft dang cho.
     */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "content_blocks_draft", columnDefinition = "TEXT")
    private java.util.Map<String, ContentBlock> contentBlocksDraft;


    /**
     * Draft cua landingCopy — mirror kieu du lieu voi cot live (raw source lang,
     * CHUA dich — dich chi chay luc publishDraft() de khong ton Azure quota cho
     * ban dang go do). NULL = khong co draft dang cho.
     */
    @Column(name = "landing_copy_draft", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> landingCopyDraft;

    /**
     * Thoi diem draft gan nhat duoc luu — NULL = khong co draft. Khac
     * {@code updatedAt} (BaseEntity, phan anh moi lan sua bat ke live/draft):
     * field nay CHI set khi ghi draft, va bi null lai khi publish/discard.
     */
    @Column(name = "draft_updated_at")
    private java.time.LocalDateTime draftUpdatedAt;

    @JsonIgnore
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
