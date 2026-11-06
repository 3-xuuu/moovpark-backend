package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Tên hiển thị của nhân viên cho biến {@code {{sender_name}}} và {@code {{owner_name}}} của mẫu thư.
 * Tra theo lô (một câu truy vấn cho cả chiến dịch) thay vì một câu cho mỗi người nhận.
 */
@Component
@RequiredArgsConstructor
public class CrmUserNames {

    private final UserRepository userRepository;
    private final com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository settingsRepository;

    public Map<Integer, String> namesOf(Collection<Integer> userIds) {
        var ids = userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        Map<Integer, String> names = new HashMap<>();
        for (User u : userRepository.findAllById(ids)) {
            if (u.getFullName() != null && !u.getFullName().isBlank()) names.put(u.getId(), u.getFullName().trim());
        }
        return names;
    }

    public String nameOf(Integer userId) {
        return userId == null ? null : namesOf(java.util.List.of(userId)).get(userId);
    }

    /**
     * Tên người gửi hiển thị cho khách: "Tên hiển thị" trong Cài đặt cá nhân nếu có, không thì họ tên tài khoản. Dùng cho
     * tên From và chữ ký để hai chỗ luôn giống nhau.
     */
    public String displayNameOf(Integer userId) {
        if (userId == null) return null;
        String custom = settingsRepository.findById(userId).map(com.moovpark.moovparkbackend.models.CrmUserSettings::getDisplayName)
                .filter(n -> !n.isBlank()).map(String::trim).orElse(null);
        return custom != null ? custom : nameOf(userId);
    }

    /** Chữ ký đầy đủ của một người gửi; null khi không có tên để ký (chữ ký không có tên thì không dựng). */
    public CrmEmailLayout.Signer signerOf(Integer userId) {
        if (userId == null) return null;
        var settings = settingsRepository.findById(userId).orElse(null);
        String name = settings != null && settings.getDisplayName() != null && !settings.getDisplayName().isBlank()
                ? settings.getDisplayName().trim() : nameOf(userId);
        if (name == null || name.isBlank()) return null;
        if (settings == null) return new CrmEmailLayout.Signer(name, null, null, null, null, null);
        // Chữ ký tự do kiểu cũ chỉ dùng khi chưa điền ô nào của chữ ký mới, để không in hai lần cùng thông tin.
        String legacy = settings.hasStructuredSignature() ? null : settings.getSignature();
        return new CrmEmailLayout.Signer(name, settings.getJobTitle(), settings.getPhone(), settings.getZalo(),
                settings.getSignatureNote(), legacy);
    }

    /** Nối tên theo id, dùng khi đã có sẵn bảng tên. */
    public static CrmTemplateRenderer.Context context(Map<Integer, String> names, Integer senderId, Integer ownerId) {
        return new CrmTemplateRenderer.Context(senderId == null ? null : names.get(senderId), ownerId == null ? null : names.get(ownerId));
    }
}
