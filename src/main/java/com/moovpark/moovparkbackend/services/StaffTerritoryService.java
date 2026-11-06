package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.repositories.CrmTerritoryRuleRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;

/**
 * Nghiệp vụ vùng nhân sự dùng chung cho controller: luật "ai được làm giám đốc nước" nằm một chỗ để thêm vùng và bật/tắt cờ
 * giám đốc cùng kiểm một luật.
 */
@Service
@RequiredArgsConstructor
public class StaffTerritoryService {

    /** Giám đốc nước chọn trong đội sales hoặc marketing; kế toán không có cấp quản lý ở CRM. */
    public static final Set<String> MANAGER_ROLES = Set.of("SYSTEM_SALES", "SYSTEM_MARKETING");

    private final StaffTerritoryRepository territoryRepository;
    private final CrmTerritoryRuleRepository ruleRepository;

    public void requireManagerRole(String role) {
        if (!MANAGER_ROLES.contains(role)) {
            throw new BusinessException("TERRITORY_MANAGER_ROLE", "Only sales or marketing accounts can be country managers.");
        }
    }

    /**
     * Xoá một dòng vùng. Bỏ vùng sales ở một nước thì luật tỉnh trỏ tới người đó ở nước ấy cũng bị xoá: để lại thì luật mồ côi
     * vẫn đếm là "tỉnh đã có người" trong tổng quan, trong khi routing bỏ qua người không còn vùng. Nằm ở service (không phải
     * controller) để mọi đường bỏ vùng đi qua cùng một luật dọn dẹp.
     */
    @Transactional
    public void removeTerritory(Long userId, String country, String role) {
        String cc = country.toUpperCase(Locale.ROOT);
        String r = role.toUpperCase(Locale.ROOT);
        territoryRepository.deleteByUserIdAndCountryAndRole(userId, cc, r);
        if ("SYSTEM_SALES".equals(r)) {
            ruleRepository.deleteByUserIdAndCountry(userId.intValue(), cc);
        }
    }

    /** Bật hoặc tắt cờ giám đốc của một dòng vùng có sẵn. */
    @Transactional
    public void setManager(Long userId, String country, String role, boolean manager) {
        String cc = country.toUpperCase(Locale.ROOT);
        String r = role.toUpperCase(Locale.ROOT);
        StaffTerritory row = territoryRepository.findById(new StaffTerritory.Key(userId, cc, r))
                .orElseThrow(() -> new ResourceNotFoundException("Territory not found."));
        if (manager) {
            requireManagerRole(r);
        }
        if (row.isManager() != manager) {
            row.setManager(manager);
            territoryRepository.save(row);
        }
    }
}
