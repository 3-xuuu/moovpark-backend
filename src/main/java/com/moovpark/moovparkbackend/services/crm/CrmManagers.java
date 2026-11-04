package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Người nhận thông báo quản lý của một nước: giám đốc đang hoạt động của nước đó, không có ai thì tất cả admin.
 *
 * <p>Tách khỏi {@code CrmAssignmentService} vì Phase C (SLA) cũng cần cùng danh sách. Hai bản sao sẽ lệch nhau khi
 * luật chọn giám đốc đổi (ví dụ thêm giám đốc khu vực).</p>
 */
@Component
@RequiredArgsConstructor
public class CrmManagers {

    private final StaffTerritoryRepository territoryRepository;
    private final UserRepository userRepository;

    public Set<Integer> of(String country, Integer except) {
        Set<Integer> ids = managerIds(country);
        Set<Integer> active = new LinkedHashSet<>();
        if (!ids.isEmpty()) {
            userRepository.findAllById(ids).stream().filter(User::isEnabled).forEach(u -> active.add(u.getId()));
        }
        // Người tạo có thể là giám đốc duy nhất của nước: bỏ họ ra TRƯỚC khi xét rỗng, nếu không danh sách gửi duyệt
        // rỗng và báo giá kẹt PENDING_L1. Rỗng thì rơi về admin đang hoạt động.
        active.remove(except);
        if (active.isEmpty()) {
            userRepository.findByRole(UserRole.SYSTEM_ADMIN).stream().filter(User::isEnabled).forEach(u -> active.add(u.getId()));
            active.remove(except);
        }
        return active;
    }

    /**
     * Nước còn giám đốc đang hoạt động nào khác {@code exceptUserId} không. Người tạo báo giá có thể là giám đốc duy nhất
     * của nước; khi đó admin phải được duyệt L1 thay, nếu không báo giá kẹt PENDING_L1 và không ai duyệt được.
     */
    public boolean hasActiveManagerOtherThan(String country, Integer exceptUserId) {
        Set<Integer> ids = managerIds(country);
        ids.remove(exceptUserId);
        if (ids.isEmpty()) return false;
        return userRepository.findAllById(ids).stream().anyMatch(User::isEnabled);
    }

    /** Người này có phải giám đốc đang hoạt động của nước không (kể cả admin vừa có dòng quản lý nước). */
    public boolean isActiveManager(String country, Integer userId) {
        if (userId == null || !managerIds(country).contains(userId)) return false;
        return userRepository.findById(userId).map(User::isEnabled).orElse(false);
    }

    private Set<Integer> managerIds(String country) {
        Set<Integer> ids = new LinkedHashSet<>();
        if (country != null) {
            for (StaffTerritory t : territoryRepository.findByCountryAndManagerTrue(country)) {
                ids.add(Math.toIntExact(t.getUserId()));
            }
        }
        return ids;
    }
}
