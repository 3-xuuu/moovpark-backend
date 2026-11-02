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

    public record View(String displayName, String locale, List<String> languages, LocalDateTime awayFrom,
                       LocalDateTime awayUntil, boolean away, String signature, String zone, boolean digestEnabled) {
    }

    public record Update(String displayName, String locale, List<String> languages, LocalDateTime awayFrom,
                         LocalDateTime awayUntil, String signature, String zone, Boolean digestEnabled) {
    }

    private final CrmUserSettingsRepository repository;

    @Transactional(readOnly = true)
    public View get(Integer userId) {
        return repository.findById(userId).map(this::view).orElseGet(() -> new View(null, null, List.of(), null, null, false, null, null, true));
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
        s.setNotificationPrefs(CrmReminderService.withDigest(s.getNotificationPrefs(), !Boolean.FALSE.equals(request.digestEnabled())));
        s.setUpdatedAt(LocalDateTime.now());
        return view(repository.save(s));
    }

    private View view(CrmUserSettings s) {
        return new View(s.getDisplayName(), s.getLocale(), s.languageList(), s.getAwayFrom(), s.getAwayUntil(),
                s.awayAt(LocalDateTime.now()), s.getSignature(), s.getZone(),
                !CrmReminderService.hasToken(s.getNotificationPrefs(), CrmReminderService.DIGEST_OFF));
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
