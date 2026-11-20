package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.TalentClassTake;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Tra tên hiển thị, huy hiệu và email thông báo của bên nhận lớp (tổ chức hoặc gia sư). */
@Component
@RequiredArgsConstructor
class TalentClassTakerDirectory {

    /**
     * @param displayName tên phụ huynh được thấy: tổ chức = tên đầy đủ; gia sư = tên đầu + chữ cái họ ("Nguyễn A.")
     * @param verified    tổ chức đã xác minh (GPKD) / gia sư đã xác minh danh tính
     * @param email       email gửi thông báo cho bên nhận; null nếu không có
     */
    record Info(String displayName, boolean verified, String email) {}

    private final PartnerRepository partners;
    private final TalentProfileRepository profiles;

    Info describe(TalentClassTake t) {
        if (t.getTakerType() == TalentClassTakerType.EMPLOYER) {
            var p = partners.findById(t.getTakerRef()).orElse(null);
            return p == null ? new Info("—", false, null) : new Info(p.getName(), p.getVerifiedAt() != null, p.getEmail());
        }
        var profile = profiles.findById(t.getTakerRef()).orElse(null);
        return profile == null ? new Info("—", false, null)
                : new Info(tutorDisplayName(profile.getFullName()), profile.getIdentityVerifiedAt() != null, profile.getEmail());
    }

    /** "Nguyễn Văn An" → "Nguyễn A.": không lộ họ tên đầy đủ trước khi phụ huynh chọn. */
    static String tutorDisplayName(String fullName) {
        if (fullName == null || fullName.isBlank()) return "Gia sư";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) return parts[0];
        String last = parts[parts.length - 1];
        return parts[0] + " " + last.substring(0, last.offsetByCodePoints(0, 1)).toUpperCase(java.util.Locale.ROOT) + ".";
    }
}
