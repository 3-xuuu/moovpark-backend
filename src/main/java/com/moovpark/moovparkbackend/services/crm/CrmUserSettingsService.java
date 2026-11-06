package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmUserSettings;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Cài đặt riêng của người dùng CRM: vắng mặt (không bị chia lead mới) và ngôn ngữ nói được (giúp giám đốc chọn người nhận).
 * Mỗi người chỉ đọc và sửa cài đặt của chính mình.
 */
@Service
@RequiredArgsConstructor
public class CrmUserSettingsService {

    private static final Pattern LANGUAGE = Pattern.compile("^[a-z]{2,3}$");
    /** Số điện thoại/Zalo: chữ số, dấu +, khoảng trắng, chấm, gạch, ngoặc. Chặn chữ để giá trị không thành link lạ. */
    static final Pattern PHONE = Pattern.compile("^\\+?[0-9 ().-]{6,29}$");

    public record View(String displayName, String locale, List<String> languages, LocalDateTime awayFrom,
                       LocalDateTime awayUntil, boolean away, String signature, String zone, boolean digestEnabled,
                       String replyAlias, String replyCopy, String replyDomain, String digestAt, boolean alwaysEmail,
                       String jobTitle, String phone, String zalo, String signatureNote) {
    }

    public record Update(String displayName, String locale, List<String> languages, LocalDateTime awayFrom,
                         LocalDateTime awayUntil, String signature, String zone, Boolean digestEnabled,
                         String replyAlias, String replyCopy, String digestAt, Boolean alwaysEmail,
                         String jobTitle, String phone, String zalo, String signatureNote) {
    }

    /** Giá trị chữ ký đang gõ (chưa lưu) để xem trước. */
    public record SignatureDraft(String displayName, String jobTitle, String phone, String zalo, String signatureNote) {
    }

    public record SignaturePreview(String html, String text) {
    }

    private static final java.util.Set<String> REPLY_COPY_MODES = java.util.Set.of("OFF", "NOTIFY", "FULL");

    private final CrmUserSettingsRepository repository;
    private final CrmReplyAliasService replyAliases;
    private final CrmUserNames userNames;
    private final CrmEmailLayout layout;
    private final CrmBrandKitService brandKits;
    @org.springframework.beans.factory.annotation.Value("${app.crm.mail.reply-domain}")
    private String replyDomain;

    @Transactional(readOnly = true)
    public View get(Integer userId) {
        return repository.findById(userId).map(this::view).orElseGet(() -> new View(null, null, List.of(), null, null, false, null, null, true, null, "NOTIFY", replyDomain, "08:00", false, null, null, null, null));
    }

    /** Ghi đè toàn bộ các trường cài đặt (PUT): trường null nghĩa là xoá giá trị đó. */
    @Transactional
    public View update(Integer userId, Update request) {
        if (request.awayFrom() != null && request.awayUntil() != null && !request.awayUntil().isAfter(request.awayFrom())) {
            throw new BusinessException("CRM_AWAY_RANGE_INVALID", "Ngày kết thúc vắng mặt phải sau ngày bắt đầu");
        }
        List<String> languages = request.languages() == null ? List.of()
                : request.languages().stream().map(l -> l == null ? "" : l.trim().toLowerCase()).filter(l -> !l.isEmpty()).distinct().toList();
        if (languages.stream().anyMatch(l -> !LANGUAGE.matcher(l).matches()) || languages.size() > 10) {
            throw new BusinessException("CRM_LANGUAGE_INVALID", "Mã ngôn ngữ gồm 2-3 chữ cái, tối đa 10 ngôn ngữ");
        }
        CrmUserSettings s = repository.findById(userId).orElseGet(() -> CrmUserSettings.builder().userId(userId).build());
        s.setDisplayName(blankToNull(request.displayName()));
        s.setLocale(blankToNull(request.locale()));
        s.setLanguages(languages.isEmpty() ? null : String.join(",", languages));
        s.setAwayFrom(request.awayFrom());
        s.setAwayUntil(request.awayUntil());
        String signature = blankToNull(request.signature());
        if (signature != null && signature.length() > 1000) {
            throw new BusinessException("CRM_SIGNATURE_TOO_LONG", "Chữ ký tối đa 1000 ký tự");
        }
        s.setSignature(signature);
        // Các ô chữ ký mới: client cũ không gửi (null) thì giữ nguyên; chuỗi rỗng là xoá.
        if (request.jobTitle() != null) s.setJobTitle(limited(request.jobTitle(), 80, "Chức danh"));
        if (request.phone() != null) s.setPhone(phone(request.phone(), "Số điện thoại"));
        if (request.zalo() != null) s.setZalo(phone(request.zalo(), "Số Zalo"));
        if (request.signatureNote() != null) s.setSignatureNote(limited(request.signatureNote(), 300, "Ghi chú chữ ký"));
        String zone = blankToNull(request.zone());
        if (zone != null) {
            try {
                java.time.ZoneId.of(zone);
            } catch (java.time.DateTimeException bad) {
                throw new BusinessException("CRM_ZONE_INVALID", "Múi giờ không hợp lệ (ví dụ Asia/Ho_Chi_Minh)");
            }
        }
        s.setZone(zone);
        // null nghĩa là bật (mặc định). Chỉ lưu khi người dùng tắt.
        // Chế độ bản sao thư trả lời: không gửi lên thì giữ nguyên, giá trị lạ bị từ chối thay vì lưu im lặng.
        if (request.replyCopy() != null) {
            String mode = request.replyCopy().trim().toUpperCase(java.util.Locale.ROOT);
            if (!REPLY_COPY_MODES.contains(mode)) {
                throw new BusinessException("CRM_REPLY_COPY_INVALID", "Bản sao thư trả lời chỉ nhận OFF, NOTIFY hoặc FULL");
            }
            s.setReplyCopy(mode);
        }
        // Đổi alias: gọi sau khi lưu các trường khác; lỗi trùng/sai dạng làm transaction này rollback toàn bộ.
        // PUT ghi đè: alias trống nghĩa là xoá, lần gửi sau sẽ tự tạo lại từ tên hiển thị.
        boolean aliasCleared = request.replyAlias() == null || request.replyAlias().isBlank();
        if (aliasCleared) s.setReplyAlias(null);
        boolean aliasChanged = !aliasCleared && !request.replyAlias().trim().equalsIgnoreCase(s.getReplyAlias());
        s.setNotificationPrefs(CrmReminderService.withDigest(s.getNotificationPrefs(), !Boolean.FALSE.equals(request.digestEnabled())));
        // "Luôn gửi email ngay": chỉ bật khi client gửi true; không gửi (client cũ) thì giữ nguyên giá trị đang có.
        if (request.alwaysEmail() != null) {
            s.setNotificationPrefs(CrmReminderService.withToken(s.getNotificationPrefs(), CrmReminderService.ALWAYS_EMAIL, request.alwaysEmail()));
        }
        // Như alwaysEmail: client cũ không gửi trường này thì giữ giá trị đang có; chuỗi rỗng là "về mặc định".
        if (request.digestAt() != null) {
            s.setDigestAt(parseDigestAt(request.digestAt()));
        }
        s.setUpdatedAt(LocalDateTime.now());
        CrmUserSettings saved = repository.save(s);
        if (aliasChanged) replyAliases.set(userId, request.replyAlias());
        return view(repository.findById(userId).orElse(saved));
    }

    /**
     * Chữ ký dựng từ giá trị chưa lưu, đúng khối sẽ nằm cuối thư 1-1. Kiểm tra giống lúc lưu nên lỗi hiện ngay khi gõ.
     * Thương hiệu là bộ mặc định toàn cầu (người dùng không gắn với một nước; thư thật lấy brand theo nước của khách).
     */
    @Transactional(readOnly = true)
    public SignaturePreview signaturePreview(Integer userId, SignatureDraft draft) {
        String name = blankToNull(draft.displayName());
        if (name == null) name = userNames.nameOf(userId);
        if (name == null) name = "MoovPark";
        CrmEmailLayout.Signer signer = new CrmEmailLayout.Signer(limited(name, 120, "Tên hiển thị"),
                limited(draft.jobTitle(), 80, "Chức danh"), phone(draft.phone(), "Số điện thoại"),
                phone(draft.zalo(), "Số Zalo"), limited(draft.signatureNote(), 300, "Ghi chú chữ ký"), null);
        CrmBrand brand = brandKits.resolve(null);
        return new SignaturePreview(layout.signerBlock(brand, signer), CrmEmailLayout.signerText(brand, signer).strip());
    }

    private View view(CrmUserSettings s) {
        return new View(s.getDisplayName(), s.getLocale(), s.languageList(), s.getAwayFrom(), s.getAwayUntil(),
                s.awayAt(LocalDateTime.now()), s.getSignature(), s.getZone(),
                !CrmReminderService.hasToken(s.getNotificationPrefs(), CrmReminderService.DIGEST_OFF),
                s.getReplyAlias(), s.getReplyCopy(), replyDomain,
                (s.getDigestAt() == null ? CrmReminderService.DIGEST_AT : s.getDigestAt()).toString(),
                CrmReminderService.hasToken(s.getNotificationPrefs(), CrmReminderService.ALWAYS_EMAIL),
                s.getJobTitle(), s.getPhone(), s.getZalo(), s.getSignatureNote());
    }

    private static String limited(String value, int max, String label) {
        String v = blankToNull(value);
        if (v != null && v.length() > max) {
            throw new BusinessException("CRM_SIGNATURE_FIELD_TOO_LONG", label + " tối đa " + max + " ký tự");
        }
        // Một dòng: xuống dòng trong chức danh/ghi chú làm vỡ bảng chữ ký và bản chữ của thư.
        return v == null ? null : v.replaceAll("[\\r\\n]+", " ");
    }

    private static String phone(String value, String label) {
        String v = blankToNull(value);
        if (v != null && !PHONE.matcher(v).matches()) {
            throw new BusinessException("CRM_SIGNATURE_PHONE_INVALID", label + " chỉ gồm chữ số, dấu +, khoảng trắng, chấm, gạch");
        }
        return v;
    }

    /** "HH:mm" → giờ nhận tóm tắt; trống = mặc định (null). Chỉ nhận giờ tròn 5 phút trong 05:00-11:55: ngoài khoảng đó vô nghĩa với "tóm tắt buổi sáng". */
    static java.time.LocalTime parseDigestAt(String value) {
        if (value == null || value.isBlank()) return null;
        java.time.LocalTime t;
        try {
            t = java.time.LocalTime.parse(value.trim());
        } catch (java.time.DateTimeException bad) {
            throw new BusinessException("CRM_DIGEST_AT_INVALID", "Giờ nhận tóm tắt phải có dạng HH:mm, ví dụ 08:00");
        }
        // Giây và nano giây bị từ chối thay vì lặng lẽ cắt: giá trị lưu phải đúng là một lựa chọn của ô chọn giờ ở web.
        if (t.getSecond() != 0 || t.getNano() != 0 || t.getMinute() % 5 != 0 || t.isBefore(java.time.LocalTime.of(5, 0)) || t.isAfter(java.time.LocalTime.of(11, 55))) {
            throw new BusinessException("CRM_DIGEST_AT_INVALID", "Giờ nhận tóm tắt từ 05:00 đến 11:55, chia hết cho 5 phút");
        }
        // 08:00 là mặc định: không lưu để đổi mặc định sau này tự áp dụng cho người chưa chọn.
        return t.equals(CrmReminderService.DIGEST_AT) ? null : t;
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
