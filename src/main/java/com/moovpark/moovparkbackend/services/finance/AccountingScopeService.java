package com.moovpark.moovparkbackend.services.finance;

import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Phạm vi nước của kế toán hệ thống trên hoá đơn subscription và báo cáo doanh thu.
 *
 * <p>WHY theo vùng: kế toán Việt Nam không cần (và không nên) thấy hoá đơn và doanh thu của Singapore. Vùng là các dòng
 * {@code staff_territories} có role {@code SYSTEM_ACCOUNTANT}, nhập ở màn Phân vùng nhân sự, cùng nguồn với sales và marketing.</p>
 *
 * <p>Tắt bằng {@code APP_ACCOUNTING_SCOPE_ENABLED=false} (mặc định): kế toán vẫn thấy tất cả như trước, để bật sau khi đã nhập
 * vùng cho từng kế toán. Bật mà kế toán chưa có vùng thì họ thấy danh sách rỗng, không phải toàn bộ.</p>
 */
@Service
public class AccountingScopeService {

    private static final String ACCOUNTANT = UserRole.SYSTEM_ACCOUNTANT.name();

    private final StaffTerritoryRepository territoryRepository;
    private final boolean enabled;

    public AccountingScopeService(StaffTerritoryRepository territoryRepository,
                                  @Value("${app.accounting.scope-enabled:false}") boolean enabled) {
        this.territoryRepository = territoryRepository;
        this.enabled = enabled;
    }

    public boolean enabled() {
        return enabled;
    }

    public AccountingScope of(User user) {
        if (!enabled || user.getRoles().contains(UserRole.SYSTEM_ADMIN)) {
            return AccountingScope.unrestricted();
        }
        Set<String> countries = territoryRepository.findByUserIdAndRole(user.getId().longValue(), ACCOUNTANT).stream()
                // Chuẩn hoá chữ hoa: cả truy vấn (UPPER(p.country) IN ...) lẫn allows() so với tập này, nên một dòng vùng lưu
                // chữ thường (chèn thẳng DB, bỏ qua controller) sẽ không bao giờ khớp và kế toán thấy rỗng mà không rõ vì sao.
                .map(t -> t.getCountry() == null ? "" : t.getCountry().trim().toUpperCase(java.util.Locale.ROOT))
                .filter(c -> !c.isEmpty()).collect(Collectors.toSet());
        return new AccountingScope(true, countries);
    }
}
