package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.utils.LanguageResolver;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Nguon chan ly duy nhat cho cau hoi: "tenant nay duoc dich noi dung sang nhung ngon ngu nao?"
 *
 * <p>WHY tach service rieng thay vi nhet vao TranslationListener?
 *   → Ba cho can cung mot cau tra loi: pipeline dich (listener), man hinh admin cho tenant
 *     tick chon, va trang public (bo chuyen ngon ngu chi nen hien thu tenant thuc su co).
 *     De logic o listener thi hai cho kia se tu suy dien lai — dung kieu lech nhau ma
 *     {@link LanguageResolver} da tung mac phai.</p>
 *
 * <p>WHY resolve len partner ROOT?
 *   → Noi dung tenant thuoc ve cay tenant, khong thuoc tung zone. Zone khong mua goi,
 *     khong tu quyet ngan sach dich. Mot lua chon cho ca cay giup khong co canh zone A
 *     co tieng Phap con zone B thi khong, tren cung mot trang.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TenantLanguageService {

    /** Chong lap vo han neu du lieu parent_id bi tro vong (du lieu ban). */
    private static final int MAX_TREE_DEPTH = 10;

    private final PartnerRepository partnerRepository;

    /**
     * Ngon ngu tenant bat (KE CA source lang) — dung cho bo chuyen ngon ngu trang public
     * va man hinh admin.
     *
     * @return danh sach da loc theo supportedLangs, giu thu tu khai bao; khong bao gio rong
     *         (it nhat co source lang).
     */
    @Transactional(readOnly = true)
    public List<String> enabledLangsFor(Integer partnerId) {
        Partner root = resolveRoot(partnerId);
        String sourceLang = sourceLangOf(root);

        List<String> configured;
        if (partnerId == null) {
            // Khong co partner = noi dung HE THONG (subscription_plan features, ...) hien
            // tren moovpark.com cho MOI khach → phai co du ngon ngu giao dien (8 lang),
            // khong phai danh sach mac dinh cua tenant (6 lang). Truoc day fr/es khach
            // thay bullet pricing tieng Viet tho vi features_i18n khong bao gio co 2 lang do.
            configured = LanguageResolver.supportedLangs();
        } else if (root != null && root.getTranslationLangs() != null
                && !root.getTranslationLangs().isEmpty()) {
            configured = root.getTranslationLangs();
        } else {
            // NULL = tenant chua tung cau hinh → thua ke danh sach toan cuc.
            configured = LanguageResolver.contentTranslationLangs();
        }

        Set<String> supported = Set.copyOf(LanguageResolver.supportedLangs());
        // LinkedHashSet: giu thu tu tenant chon, dedupe, va cho phep them source lang vao dau.
        Set<String> result = new LinkedHashSet<>();
        result.add(sourceLang);
        for (String lang : configured) {
            String normalized = lang == null ? null : lang.trim().toLowerCase();
            if (normalized != null && supported.contains(normalized)) {
                result.add(normalized);
            }
        }
        return new ArrayList<>(result);
    }

    /**
     * Ngon ngu can goi Azure dich sang = enabled TRU source lang.
     *
     * <p>Dich tu vi sang vi la no-op nhung van ton quota → luon loai source ra.</p>
     */
    @Transactional(readOnly = true)
    public List<String> targetLangsFor(Integer partnerId, String sourceLang) {
        String source = (sourceLang == null || sourceLang.isBlank())
                ? sourceLangOf(resolveRoot(partnerId))
                : sourceLang.trim().toLowerCase();
        return enabledLangsFor(partnerId).stream()
                .filter(l -> !l.equalsIgnoreCase(source))
                .toList();
    }

    /**
     * Ngon ngu de NOI VOI nguoi dung cua tenant nay — thong bao day, email he thong.
     *
     * <p>WHY dung sourceLang cua ROOT chu khong tu derive lai tu country: sourceLang da
     * duoc chot theo country ngay luc tao account (PartnerServiceImpl) va la thu tenant
     * co the sua; derive lai o day tao ra duong thu hai co the lech voi duong thu nhat —
     * dung kieu lech ma {@link LanguageResolver} sinh ra de tranh. Chi khi sourceLang
     * trong (du lieu cu) moi rot ve country.</p>
     *
     * <p>Day KHONG phai ngon ngu cua tung nguoi nhan: he chua luu ngon ngu ua dung cua
     * phu huynh. Khi co cot do, doi call-site sang doc no; catalog khong phai sua.</p>
     */
    @Transactional(readOnly = true)
    public String uiLangFor(Integer partnerId) {
        Partner root = resolveRoot(partnerId);
        if (root != null && (root.getSourceLang() == null || root.getSourceLang().isBlank())) {
            return LanguageResolver.fromCountry(root.getCountry());
        }
        return sourceLangOf(root);
    }

    /** Tenant co bat cong duyet ban dich khong (mac dinh false → giu hanh vi cu). */
    @Transactional(readOnly = true)
    public boolean requiresApproval(Integer partnerId) {
        Partner root = resolveRoot(partnerId);
        return root != null && root.isRequireTranslationApproval();
    }

    /**
     * Mac dinh cho tenant TAO MOI: chi source lang + tieng Anh.
     *
     * <p>WHY khong lay het 6 ngon ngu nhu tenant cu? Tenant moi chua co khach o cac thi
     * truong do; bat san la tra tien dich cho noi dung khong ai doc. Ho tu bat them khi
     * that su can.</p>
     */
    public static List<String> defaultLangsForNewTenant(String sourceLang) {
        String source = (sourceLang == null || sourceLang.isBlank())
                ? LanguageResolver.DEFAULT_LANG
                : sourceLang.trim().toLowerCase();
        Set<String> langs = new LinkedHashSet<>();
        langs.add(source);
        langs.add("en");
        return new ArrayList<>(langs);
    }

    /** Leo len goc cay tenant. Tra null neu khong tim thay partner (du lieu da bi xoa). */
    /**
     * Bật {@code lang} cho tenant nếu chưa bật (idempotent). Gọi khi admin bấm "Dịch sang <ngôn ngữ>".
     *
     * <p>WHY tự bật? Bộ chuyển ngôn ngữ trang public chỉ hiện ngôn ngữ trong {@link #enabledLangsFor}; dịch xong mà
     * ngôn ngữ chưa bật thì khách không bao giờ thấy bản dịch, nên bấm dịch coi như đồng ý bật. Tenant chưa từng cấu hình
     * ({@code translationLangs = NULL}) kế thừa danh sách mặc định: phải chép danh sách đó ra trước khi thêm, nếu không
     * thêm một ngôn ngữ sẽ làm mất các ngôn ngữ mặc định.</p>
     */
    @Transactional
    public void ensureEnabled(Integer partnerId, String lang) {
        Partner root = resolveRoot(partnerId);
        if (root == null || lang == null) return;
        String normalized = lang.trim().toLowerCase();
        if (!LanguageResolver.supportedLangs().contains(normalized)) return;
        if (normalized.equals(sourceLangOf(root))) return;

        List<String> current = root.getTranslationLangs() != null && !root.getTranslationLangs().isEmpty()
                ? new ArrayList<>(root.getTranslationLangs())
                : new ArrayList<>(LanguageResolver.contentTranslationLangs());
        if (current.contains(normalized)) {
            // Đã nằm trong danh sách mặc định kế thừa nhưng chưa lưu: không cần ghi gì.
            return;
        }
        current.add(normalized);
        root.setTranslationLangs(current);
        partnerRepository.save(root);
        log.info("Bat ngon ngu '{}' cho partner#{} khi tenant bam dich", normalized, root.getId());
    }

    private Partner resolveRoot(Integer partnerId) {
        if (partnerId == null) return null;
        Partner current = partnerRepository.findById(partnerId).orElse(null);
        int depth = 0;
        while (current != null && current.getParentId() != null && depth++ < MAX_TREE_DEPTH) {
            Partner parent = partnerRepository.findById(current.getParentId()).orElse(null);
            if (parent == null) break;
            current = parent;
        }
        if (depth >= MAX_TREE_DEPTH) {
            log.warn("Partner tree depth >= {} khi resolve root tu partner#{} — nghi ngo parent_id tro vong",
                    MAX_TREE_DEPTH, partnerId);
        }
        return current;
    }

    private String sourceLangOf(Partner root) {
        if (root != null && root.getSourceLang() != null && !root.getSourceLang().isBlank()) {
            return root.getSourceLang().trim().toLowerCase();
        }
        return LanguageResolver.DEFAULT_LANG;
    }
}
