package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ma trận quyền của CRM: một vai trò, một hàng, đọc từ {@link CrmAccess}. */
class CrmAccessTest {

    private static User user(boolean active, UserRole... roles) {
        return User.builder().username("u@test.local").email("u@test.local").password("x").fullName("u")
                .isActive(active).roles(Set.of(roles)).build();
    }

    @Test
    @DisplayName("Ma trận quyền theo vai trò")
    void permissionMatrix() {
        User admin = user(true, UserRole.SYSTEM_ADMIN);
        User sales = user(true, UserRole.SYSTEM_SALES);
        User marketing = user(true, UserRole.SYSTEM_MARKETING);
        User outsider = user(true, UserRole.CENTER);

        // đủ điều kiện làm người phụ trách: admin và sales
        assertTrue(CrmAccess.canOwn(admin));
        assertTrue(CrmAccess.canOwn(sales));
        assertFalse(CrmAccess.canOwn(marketing));
        assertFalse(CrmAccess.canOwn(outsider));

        // xem số liệu cả đội: admin và marketing
        assertTrue(CrmAccess.canViewTeam(admin));
        assertTrue(CrmAccess.canViewTeam(marketing));
        assertFalse(CrmAccess.canViewTeam(sales));

        // ghi đồng ý: admin và marketing; mở lại cầu dao và xuất đầy đủ: chỉ admin
        assertTrue(CrmAccess.canGrantConsent(marketing));
        assertFalse(CrmAccess.canGrantConsent(sales));
        assertTrue(CrmAccess.canResume(admin));
        assertFalse(CrmAccess.canResume(marketing));
        assertTrue(CrmAccess.canExport(admin));
        assertFalse(CrmAccess.canExport(sales));

        // hiện thông tin liên hệ: mọi nhân viên CRM, không ai ngoài
        for (User crm : new User[]{admin, sales, marketing}) assertTrue(CrmAccess.canReveal(crm));
        assertFalse(CrmAccess.canReveal(outsider));
        assertFalse(CrmAccess.isCrmUser(outsider));
    }

    @Test
    @DisplayName("Tài khoản sales đã khoá không được làm người phụ trách")
    void disabledSalesCannotOwn() {
        assertFalse(CrmAccess.canOwn(user(false, UserRole.SYSTEM_SALES)));
    }

    @Test
    @DisplayName("Các hằng @PreAuthorize khớp với các hàm can...")
    void constantsMatch() {
        assertEquals("hasRole('SYSTEM_ADMIN')", CrmAccess.ADMIN);
        assertTrue(CrmAccess.ALL_CRM.contains("SYSTEM_SALES") && CrmAccess.ALL_CRM.contains("SYSTEM_MARKETING"));
        assertFalse(CrmAccess.MARKETING.contains("SYSTEM_SALES"));
        assertFalse(CrmAccess.SALES.contains("SYSTEM_MARKETING"));
    }
}
