package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.crm.CrmLeadBoardService.QueueRow;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Hàng chờ điều phối lead: dòng phải mang tên trung tâm và nước để màn hình hiện tên thay cho "#id".
 * DB test dùng chung giữa các lớp nên khách thử được đặt ngày tạo rất cũ để luôn đứng đầu hàng chờ.
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=false", "app.crm.leads.enabled=true"})
@ActiveProfiles("test")
class CrmLeadBoardIT extends CrmScopeTestSupport {

    @Autowired CrmLeadBoardService board;

    @Test
    @DisplayName("Hàng chờ điều phối trả tên trung tâm và nước của khách chưa có người phụ trách")
    void queue_carries_center_name_and_country() {
        User director = user("Giám đốc VN", UserRole.SYSTEM_SALES);
        territory(director, "VN", UserRole.SYSTEM_SALES, true);

        Integer contactId = contact("lb-" + uid(), "VN", null, null);
        String centerName = "Trung tâm Hàng chờ " + uid();
        jdbc.update("UPDATE crm_contacts SET center_name = ?, created_at = '2000-01-01 00:00:00', stage = 'NEW', "
                + "assignment_status = NULL WHERE id = ?", centerName, contactId);

        QueueRow row = board.board(guard.scopeOf(director), "VN", null, null).queue().stream()
                .filter(r -> r.contactId().equals(contactId)).findFirst().orElse(null);

        assertNotNull(row, "khách chưa có người phụ trách phải nằm trong hàng chờ");
        assertEquals(centerName, row.centerName());
        assertEquals("VN", row.country());
    }
}
