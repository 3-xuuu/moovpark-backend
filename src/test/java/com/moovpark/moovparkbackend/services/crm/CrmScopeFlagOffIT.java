package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cờ {@code app.crm.scope-enabled} tắt (mặc định lúc triển khai trước): ai cũng THẤY mọi khách như cũ, nhưng quyền QUẢN LÝ
 * (quy tắc vùng, chia lại) không được mở cho mọi sales.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmScopeFlagOffIT {

    @Autowired CrmScopeService scopeService;
    @Autowired CrmTerritoryRuleService ruleService;
    @Autowired CrmRoutingService routingService;
    @Autowired UserRepository userRepository;

    private User user(UserRole role) {
        String email = "off-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
        return userRepository.save(User.builder().username(email).email(email).password("{noop}x").fullName("U")
                .isActive(true).roles(Set.of(role)).build());
    }

    @Test
    @DisplayName("Cờ tắt: sales thấy mọi khách nhưng không sửa được quy tắc vùng và không chia lại được; admin thì được")
    void visibilityStaysOpenButManagementStaysClosed() {
        assertFalse(scopeService.enabled());
        User sales = user(UserRole.SYSTEM_SALES);
        User admin = user(UserRole.SYSTEM_ADMIN);
        var salesScope = scopeService.of(sales);

        assertTrue(salesScope.isGlobal(), "cờ tắt: thấy mọi khách như trước");
        assertFalse(salesScope.canReassignIn("VN"), "nhưng không có quyền quản lý nước nào");
        assertThrows(ForbiddenException.class, () -> ruleService.add(sales, salesScope, "VN", null, null, sales.getId()));
        assertThrows(ForbiddenException.class, () -> routingService.rerouteUnassigned(sales, salesScope));
        assertEquals(java.util.List.of(), ruleService.list(salesScope, null), "không thấy quy tắc của ai");
        assertTrue(scopeService.of(admin).canReassignIn("VN"));
    }
}
