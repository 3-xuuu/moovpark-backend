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
        Set<Integer> ids = new LinkedHashSet<>();
        if (country != null) {
            for (StaffTerritory t : territoryRepository.findByCountryAndManagerTrue(country)) {
                ids.add(Math.toIntExact(t.getUserId()));
            }
        }
        Set<Integer> active = new LinkedHashSet<>();
        if (!ids.isEmpty()) {
            userRepository.findAllById(ids).stream().filter(User::isEnabled).forEach(u -> active.add(u.getId()));
        }
        if (active.isEmpty()) {
            userRepository.findByRole(UserRole.SYSTEM_ADMIN).stream().filter(User::isEnabled).forEach(u -> active.add(u.getId()));
        }
        active.remove(except);
        return active;
    }
}
