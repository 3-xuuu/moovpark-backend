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

    /** Nối tên theo id, dùng khi đã có sẵn bảng tên. */
    public static CrmTemplateRenderer.Context context(Map<Integer, String> names, Integer senderId, Integer ownerId) {
        return new CrmTemplateRenderer.Context(senderId == null ? null : names.get(senderId), ownerId == null ? null : names.get(ownerId));
    }
}
