package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmTerritoryRuleRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Tính {@link CrmScope} của một người dùng.
 *
 * <pre>
 * SYSTEM_ADMIN                    → GLOBAL
 * giám đốc nước (is_manager)      → COUNTRIES: mọi khách của các nước đó
 * marketing có vùng               → COUNTRIES: khách của các nước đó
 * marketing không có vùng         → GLOBAL
 * sales                           → REP: khách của mình + khách chưa gán khớp quy tắc vùng của mình
 * sales không có vùng             → chỉ khách của mình
 * </pre>
 *
 * <p>Kho chưa gán của sales: các quy tắc {@code crm_territory_rules} của người đó; và với nước mà họ có vùng nhưng nước
 * đó CHƯA có quy tắc nào, cả nước. WHY: nước chưa chia theo tỉnh thì mọi sales của nước chia chung kho chưa gán; khi giám
 * đốc đã nhập quy tắc thì chỉ còn người khớp quy tắc thấy, khớp với cách {@code CrmRoutingService} chia.</p>
 *
 * <p>Tắt hẳn bằng {@code APP_CRM_SCOPE_ENABLED=false} (mặc định) cho tới khi vùng được nhập trên prod: ai cũng thấy mọi
 * khách như trước (GLOBAL), nhưng quyền QUẢN LÝ (admin, giám đốc nước) vẫn được tính thật. Kết quả được nhớ trong request
 * hiện tại, vì một request đụng nhiều chỗ cần phạm vi.</p>
 */
@Service
public class CrmScopeService {

    private static final String SALES = UserRole.SYSTEM_SALES.name();
    private static final String MARKETING = UserRole.SYSTEM_MARKETING.name();

    private final StaffTerritoryRepository territoryRepository;
    private final CrmTerritoryRuleRepository ruleRepository;
    private final boolean enabled;

    public CrmScopeService(StaffTerritoryRepository territoryRepository, CrmTerritoryRuleRepository ruleRepository,
                           @Value("${app.crm.scope-enabled:false}") boolean enabled) {
        this.territoryRepository = territoryRepository;
        this.ruleRepository = ruleRepository;
        this.enabled = enabled;
    }

    public boolean enabled() {
        return enabled;
    }

    public CrmScope of(User user) {
        String cacheKey = "crm.scope." + user.getId();
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        if (request != null && request.getAttribute(cacheKey, RequestAttributes.SCOPE_REQUEST) instanceof CrmScope cached) {
            return cached;
        }
        CrmScope scope = compute(user);
        if (request != null) {
            request.setAttribute(cacheKey, scope, RequestAttributes.SCOPE_REQUEST);
        }
        return scope;
    }

    private CrmScope compute(User user) {
        boolean admin = user.getRoles().contains(UserRole.SYSTEM_ADMIN);
        List<StaffTerritory> rows = territoryRepository.findByUserId(user.getId().longValue());

        // Quyền quản lý (giám đốc nước) tính LUÔN, kể cả khi phạm vi dữ liệu tắt: màn quy tắc vùng và nút "Gán lại" là
        // tính năng mới chỉ dành cho admin/giám đốc, không được mở cho mọi sales chỉ vì cờ đang tắt.
        Set<String> managerCountries = new LinkedHashSet<>();
        for (StaffTerritory t : rows) {
            if (t.isManager() && (SALES.equals(t.getRole()) || MARKETING.equals(t.getRole()))) {
                managerCountries.add(t.getCountry());
            }
        }
        if (!enabled) {
            // Cờ tắt: ai cũng thấy mọi khách như trước; chỉ thông tin quản lý ở trên được giữ.
            return new CrmScope(CrmScope.Level.GLOBAL, Set.of(), user.getId(), List.of(), Set.copyOf(managerCountries), admin);
        }
        if (admin) {
            return new CrmScope(CrmScope.Level.GLOBAL, Set.of(), user.getId(), List.of(), Set.of(), true);
        }
        Set<String> countries = new LinkedHashSet<>(managerCountries);

        boolean isMarketing = user.getRoles().contains(UserRole.SYSTEM_MARKETING);
        boolean isSales = user.getRoles().contains(UserRole.SYSTEM_SALES);
        if (isMarketing) {
            Set<String> marketingCountries = new LinkedHashSet<>();
            rows.stream().filter(t -> MARKETING.equals(t.getRole())).forEach(t -> marketingCountries.add(t.getCountry()));
            // Marketing không gắn nước là HQ marketing: thấy toàn cầu.
            if (marketingCountries.isEmpty() && !isSales) {
                return new CrmScope(CrmScope.Level.GLOBAL, Set.of(), user.getId(), List.of(), Set.copyOf(managerCountries), false);
            }
            countries.addAll(marketingCountries);
        }

        List<CrmScope.Coverage> coverage = new ArrayList<>();
        if (isSales) {
            Set<String> salesCountries = new LinkedHashSet<>();
            rows.stream().filter(t -> SALES.equals(t.getRole())).forEach(t -> salesCountries.add(t.getCountry()));
            ruleRepository.findByUserId(user.getId())
                    .forEach(r -> coverage.add(new CrmScope.Coverage(r.getCountry(), r.getSubdivisionCode())));
            for (String country : salesCountries) {
                // Nước chưa có quy tắc nào: cả nước là kho chung của sales ở nước đó.
                if (!ruleRepository.existsByCountry(country)) {
                    coverage.add(new CrmScope.Coverage(country, null));
                }
            }
        }

        // UAT 10.2.1: SYSTEM_SALES chưa được gán vùng vẫn phải thấy lead public của tenant
        // (trước đây REP + managerCountries rỗng làm màn lead trả 0). Có vùng thì vẫn scope theo vùng.
        if (isSales && rows.isEmpty()) {
            return new CrmScope(CrmScope.Level.GLOBAL, Set.of(), user.getId(), List.of(), Set.copyOf(managerCountries), false);
        }
        CrmScope.Level level = countries.isEmpty() ? CrmScope.Level.REP : CrmScope.Level.COUNTRIES;
        return new CrmScope(level, Set.copyOf(countries), user.getId(), List.copyOf(coverage), Set.copyOf(managerCountries), false);
    }
}
