package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.models.CrmBrandKit;
import com.moovpark.moovparkbackend.repositories.CrmBrandKitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Brand kit của thư CRM: bộ mặc định toàn cầu và ghi đè theo nước.
 *
 * <p>Thứ tự lấy từng trường: dòng của nước → dòng mặc định → cấu hình yml ({@link CrmEmailLayout#defaultBrand()}).
 * WHY ghép từng trường thay vì chọn nguyên một dòng: nước chỉ cần đổi logo và địa chỉ pháp nhân thì không phải chép lại
 * màu, font, mạng xã hội, và khi bộ mặc định đổi màu thì mọi nước tự theo.</p>
 *
 * <p>Mọi giá trị được kiểm trước khi lưu (màu hex, URL https, font trong danh sách) vì chúng được chèn vào thuộc tính
 * style và href của thư gửi khách: không kiểm thì một giá trị xấu phá thư hoặc chèn link lạ vào mọi thư của nước đó.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmBrandKitService {

    public static final String AUDIT_SAVED = "BRAND_KIT_SAVED";
    public static final String AUDIT_DELETED = "BRAND_KIT_DELETED";

    private static final Pattern MARKET = Pattern.compile("^[A-Z]{2}$");
    private static final long CACHE_MS = 60_000;
    private static final TypeReference<Map<String, String>> SOCIAL_TYPE = new TypeReference<>() {};

    /**
     * Giá trị người dùng nhập (cũng là dạng trả về của "giá trị riêng của dòng này"). Trường null = kế thừa.
     * {@code social} là bản đồ mạng xã hội → URL.
     */
    public record Input(String brandName, String logoUrl, String logoDarkUrl, Integer logoWidth,
                        String primaryColor, String secondaryColor, String accentColor, String textColor,
                        String pageBgColor, String footerBgColor, String fontKey, String companyName, String tagline,
                        String legalAddress, String siteUrl, String privacyUrl, Map<String, String> social,
                        String footerText, String signatureStyle) {
    }

    /**
     * @param values    giá trị riêng của dòng này (null = kế thừa); rỗng hết nếu dòng chưa tồn tại
     * @param effective giá trị thực sự dùng cho thư của nước này
     * @param inherited giá trị nếu bỏ ghi đè của nước này (mặc định + yml): hiện làm chữ gợi ý cạnh ô để trống
     */
    public record KitView(String market, boolean exists, Input values, CrmBrand effective, CrmBrand inherited,
                          Integer revision, LocalDateTime updatedAt) {
    }

    private record Cached(CrmBrand brand, long expiresAt) {}

    private final CrmBrandKitRepository repository;
    private final CrmEmailLayout layout;
    private final CrmAuditService auditService;
    private final ObjectMapper objectMapper;

    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    // ───────────────────────── đọc ─────────────────────────

    /**
     * Thương hiệu dùng cho thư gửi khách ở nước {@code market} (null hoặc mã lạ → mặc định). Có bộ nhớ đệm 60 giây:
     * đường này chạy cho từng thư của chiến dịch. Sau khi lưu, bản của node hiện tại được xoá ngay; node khác tự hết hạn.
     */
    @Transactional(readOnly = true)
    public CrmBrand resolve(String market) {
        String key = normalizeOrNull(market);
        String cacheKey = key == null ? "*" : key;
        long now = System.currentTimeMillis();
        Cached hit = cache.get(cacheKey);
        if (hit != null && hit.expiresAt() > now) return hit.brand();
        CrmBrand brand = compute(key, true);
        cache.put(cacheKey, new Cached(brand, now + CACHE_MS));
        return brand;
    }

    /** Địa chỉ pháp nhân in ở chân thư (thay cấu hình yml {@code sender-identity} khi brand kit có nhập). Có thể null. */
    public String legalAddress(String market) {
        return resolve(market).legalAddress();
    }

    @Transactional(readOnly = true)
    public KitView view(String market) {
        String key = requireMarketOrDefault(market);
        CrmBrandKit row = key == null ? repository.findDefault().orElse(null) : repository.findByMarket(key).orElse(null);
        return new KitView(key == null ? "default" : key, row != null, row == null ? emptyInput() : inputOf(row),
                compute(key, true), compute(key, false), row == null ? null : row.getRevision(),
                row == null ? null : row.getUpdatedAt());
    }

    /** Mã nước đang có ghi đè riêng (không gồm bộ mặc định), theo thứ tự chữ cái. */
    @Transactional(readOnly = true)
    public List<String> overriddenMarkets() {
        return repository.findAll().stream().map(CrmBrandKit::getMarketCode).filter(m -> m != null).sorted().toList();
    }

    /**
     * Dựng thương hiệu từ giá trị CHƯA lưu để xem trước. Cùng đường ghép với {@link #resolve} nên xem trước đúng với thư thật.
     */
    @Transactional(readOnly = true)
    public CrmBrand draft(String market, Input input) {
        String key = requireMarketOrDefault(market);
        Input clean = validate(input);
        CrmBrand base = compute(key, false);
        return overlay(base, clean);
    }

    // ───────────────────────── ghi ─────────────────────────

    /** Ghi đè toàn bộ giá trị của một dòng (PUT): trường null nghĩa là xoá ghi đè, kế thừa lại. */
    @Transactional
    public KitView save(String market, Input input, Integer actorUserId, Integer expectedRevision) {
        String key = requireMarketOrDefault(market);
        Input clean = validate(input);
        CrmBrandKit row = (key == null ? repository.findDefault() : repository.findByMarket(key))
                .orElseGet(() -> CrmBrandKit.builder().marketCode(key).build());
        // Hai admin cùng sửa một bộ: bản lưu sau không được âm thầm ghi đè bản trước (như mẫu thư, dùng revision).
        if (expectedRevision != null && row.getId() != null && !expectedRevision.equals(row.getRevision())) {
            throw new ConflictException("CRM_BRAND_CONFLICT", "Brand kit đã được sửa bởi người khác; hãy tải lại trước khi lưu");
        }
        apply(row, clean);
        row.setRevision(row.getRevision() == null ? 1 : row.getRevision() + 1);
        row.setUpdatedByUserId(actorUserId);
        row.setUpdatedAt(LocalDateTime.now());
        try {
            repository.saveAndFlush(row);
        } catch (DataIntegrityViolationException raceOnFirstSave) {
            // Hai admin cùng tạo dòng đầu của một nước: index duy nhất chỉ cho một bên thắng.
            throw new ConflictException("CRM_BRAND_CONFLICT", "Brand kit vừa được tạo bởi người khác; hãy tải lại trước khi lưu");
        }
        auditService.record(AUDIT_SAVED, actorUserId, null, null, Map.of("market", key == null ? "default" : key));
        clearCacheAfterCommit();
        return view(market);
    }

    /** Overload cho code cũ và test: không kiểm xung đột. */
    @Transactional
    public KitView save(String market, Input input, Integer actorUserId) {
        return save(market, input, actorUserId, null);
    }

    /**
     * Xoá đệm SAU khi commit: xoá trước commit thì một {@link #resolve} chen vào giữa sẽ đệm lại giá trị cũ thêm 60 giây.
     * Không có transaction (gọi ngoài) thì xoá ngay.
     */
    private void clearCacheAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.clear();
                }
            });
        } else {
            cache.clear();
        }
    }

    /** Xoá ghi đè của một nước (quay về mặc định). Bộ mặc định không xoá được: muốn bỏ thì lưu lại với mọi trường trống. */
    @Transactional
    public void deleteOverride(String market, Integer actorUserId) {
        String key = requireMarketOrDefault(market);
        if (key == null) {
            throw new BusinessException("CRM_BRAND_DEFAULT_NOT_DELETABLE", "Không xoá được bộ mặc định. Hãy xoá từng trường thay vì xoá cả bộ");
        }
        repository.findByMarket(key).ifPresent(row -> {
            repository.delete(row);
            auditService.record(AUDIT_DELETED, actorUserId, null, null, Map.of("market", key));
        });
        clearCacheAfterCommit();
    }

    // ───────────────────────── ghép giá trị ─────────────────────────

    /** @param includeOwn true = gồm cả ghi đè của chính nước này; false = chỉ mặc định + yml (giá trị kế thừa). */
    private CrmBrand compute(String market, boolean includeOwn) {
        CrmBrand brand = layout.defaultBrand();
        CrmBrandKit def = repository.findDefault().orElse(null);
        if (def != null) brand = overlay(brand, inputOf(def));
        if (includeOwn && market != null) {
            CrmBrandKit own = repository.findByMarket(market).orElse(null);
            if (own != null) brand = overlay(brand, inputOf(own));
        }
        return brand;
    }

    /** Trường nào của {@code in} khác null thì thay vào {@code base}. */
    static CrmBrand overlay(CrmBrand base, Input in) {
        Map<String, String> social = base.social();
        if (in.social() != null && !in.social().isEmpty()) {
            social = new LinkedHashMap<>(base.social() == null ? Map.of() : base.social());
            social.putAll(in.social());
        }
        return new CrmBrand(
                pick(in.brandName(), base.name()), pick(in.logoUrl(), base.logoUrl()), pick(in.logoDarkUrl(), base.logoDarkUrl()),
                in.logoWidth() != null ? in.logoWidth() : base.logoWidth(),
                pick(in.primaryColor(), base.primary()), pick(in.secondaryColor(), base.secondary()), pick(in.accentColor(), base.accent()),
                pick(in.textColor(), base.text()), pick(in.pageBgColor(), base.pageBg()), pick(in.footerBgColor(), base.footerBg()),
                pick(in.fontKey(), base.fontKey()), pick(in.companyName(), base.companyName()), pick(in.tagline(), base.tagline()),
                pick(in.legalAddress(), base.legalAddress()), pick(in.siteUrl(), base.siteUrl()), pick(in.privacyUrl(), base.privacyUrl()),
                social, pick(in.footerText(), base.footerText()), pick(in.signatureStyle(), base.signatureStyle()));
    }

    private static String pick(String own, String inherited) {
        return own != null ? own : inherited;
    }

    // ───────────────────────── kiểm tra giá trị ─────────────────────────

    private Input validate(Input in) {
        if (in == null) return emptyInput();
        Integer width = in.logoWidth();
        if (width != null && (width < 60 || width > 400)) {
            throw invalid("Độ rộng logo từ 60 đến 400 px");
        }
        String font = blankToNull(in.fontKey());
        if (font != null) {
            font = font.toUpperCase(Locale.ROOT);
            if (!CrmBrand.FONTS.containsKey(font)) throw invalid("Font không nằm trong danh sách cho phép");
        }
        String signature = blankToNull(in.signatureStyle());
        if (signature != null) {
            signature = signature.toUpperCase(Locale.ROOT);
            if (!CrmBrand.SIGNATURE_PLAIN.equals(signature) && !CrmBrand.SIGNATURE_BRANDED.equals(signature)) {
                throw invalid("Kiểu chữ ký chỉ nhận PLAIN hoặc BRANDED");
            }
        }
        Map<String, String> social = null;
        if (in.social() != null) {
            social = new LinkedHashMap<>();
            for (var e : in.social().entrySet()) {
                String url = blankToNull(e.getValue());
                if (url == null) continue;
                String name = e.getKey() == null ? "" : e.getKey().toLowerCase(Locale.ROOT);
                if (!CrmBrand.SOCIAL_LABELS.containsKey(name)) throw invalid("Mạng xã hội không được hỗ trợ: " + e.getKey());
                social.put(name, httpsUrl(url, 300, "Liên kết " + CrmBrand.SOCIAL_LABELS.get(name)));
            }
        }
        return new Input(
                text(in.brandName(), 80, "Tên thương hiệu"), httpsUrlOrNull(in.logoUrl(), 500, "Logo"),
                httpsUrlOrNull(in.logoDarkUrl(), 500, "Logo nền tối"), width,
                color(in.primaryColor(), "Màu chính"), color(in.secondaryColor(), "Màu phụ"), color(in.accentColor(), "Màu nhấn"),
                color(in.textColor(), "Màu chữ"), color(in.pageBgColor(), "Màu nền thư"), color(in.footerBgColor(), "Màu chân thư"),
                font, text(in.companyName(), 120, "Tên công ty"), text(in.tagline(), 160, "Khẩu hiệu"),
                text(in.legalAddress(), 400, "Địa chỉ pháp nhân"), httpsUrlOrNull(in.siteUrl(), 300, "Website"),
                httpsUrlOrNull(in.privacyUrl(), 300, "Chính sách bảo mật"), social,
                text(in.footerText(), 500, "Chữ chân thư"), signature);
    }

    private static String color(String v, String label) {
        String c = blankToNull(v);
        if (c == null) return null;
        if (!CrmBrand.HEX.matcher(c).matches()) throw invalid(label + " phải có dạng #rrggbb");
        return c.toLowerCase(Locale.ROOT);
    }

    private static String text(String v, int max, String label) {
        String t = blankToNull(v);
        if (t == null) return null;
        // Bỏ ký tự điều khiển (trừ xuống dòng): chặn chèn header/kiểu lạ qua chữ nhập tay. Layout vẫn escape khi in.
        t = t.replaceAll("[\\p{Cntrl}&&[^\\n]]", "");
        if (t.length() > max) throw invalid(label + " tối đa " + max + " ký tự");
        return t;
    }

    private static String httpsUrlOrNull(String v, int max, String label) {
        String u = blankToNull(v);
        return u == null ? null : httpsUrl(u, max, label);
    }

    private static String httpsUrl(String u, int max, String label) {
        if (u.length() > max) throw invalid(label + " tối đa " + max + " ký tự");
        if (!CrmEmailLayout.heroOk(u) || u.chars().anyMatch(ch -> ch <= ' ' || ch == '"' || ch == '<' || ch == '>')) {
            throw invalid(label + " phải là liên kết https hợp lệ");
        }
        return u;
    }

    private static BusinessException invalid(String message) {
        return new BusinessException("CRM_BRAND_INVALID", message);
    }

    // ───────────────────────── chuyển đổi ─────────────────────────

    private void apply(CrmBrandKit row, Input in) {
        row.setBrandName(in.brandName());
        row.setLogoUrl(in.logoUrl());
        row.setLogoDarkUrl(in.logoDarkUrl());
        row.setLogoWidth(in.logoWidth());
        row.setPrimaryColor(in.primaryColor());
        row.setSecondaryColor(in.secondaryColor());
        row.setAccentColor(in.accentColor());
        row.setTextColor(in.textColor());
        row.setPageBgColor(in.pageBgColor());
        row.setFooterBgColor(in.footerBgColor());
        row.setFontKey(in.fontKey());
        row.setCompanyName(in.companyName());
        row.setTagline(in.tagline());
        row.setLegalAddress(in.legalAddress());
        row.setSiteUrl(in.siteUrl());
        row.setPrivacyUrl(in.privacyUrl());
        row.setSocial(in.social() == null || in.social().isEmpty() ? null : toJson(in.social()));
        row.setFooterText(in.footerText());
        row.setSignatureStyle(in.signatureStyle());
    }

    private Input inputOf(CrmBrandKit r) {
        return new Input(r.getBrandName(), r.getLogoUrl(), r.getLogoDarkUrl(), r.getLogoWidth(), r.getPrimaryColor(),
                r.getSecondaryColor(), r.getAccentColor(), r.getTextColor(), r.getPageBgColor(), r.getFooterBgColor(),
                r.getFontKey(), r.getCompanyName(), r.getTagline(), r.getLegalAddress(), r.getSiteUrl(), r.getPrivacyUrl(),
                fromJson(r.getSocial()), r.getFooterText(), r.getSignatureStyle());
    }

    private static Input emptyInput() {
        return new Input(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null);
    }

    private String toJson(Map<String, String> social) {
        try {
            return objectMapper.writeValueAsString(social);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được mạng xã hội của brand kit", e);
        }
    }

    private Map<String, String> fromJson(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, SOCIAL_TYPE);
        } catch (JsonProcessingException e) {
            // Dữ liệu hỏng không được làm hỏng việc gửi thư: bỏ phần mạng xã hội và ghi cảnh báo.
            log.warn("[CRM-BRAND] social JSON không đọc được, bỏ qua");
            return null;
        }
    }

    // ───────────────────────── mã nước ─────────────────────────

    private static String normalizeOrNull(String market) {
        if (market == null) return null;
        String m = market.trim().toUpperCase(Locale.ROOT);
        return MARKET.matcher(m).matches() ? m : null;
    }

    /** "default" hoặc rỗng → null (bộ mặc định); mã nước hợp lệ → viết hoa; còn lại báo lỗi. */
    private static String requireMarketOrDefault(String market) {
        if (market == null || market.isBlank() || "default".equalsIgnoreCase(market.trim())) return null;
        String m = normalizeOrNull(market);
        if (m == null) throw invalid("Mã nước gồm 2 chữ cái (ví dụ VN, SG) hoặc \"default\"");
        return m;
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
