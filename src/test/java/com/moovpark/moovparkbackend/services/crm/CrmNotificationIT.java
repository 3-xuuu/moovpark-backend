package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.EmailService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** Thông báo CRM: chống trùng, chỉ chủ thông báo đọc được, email LEAD_ASSIGNED gửi đúng một lần. */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.leads.enabled=true",
        "app.crm.leads.job-delay-ms=86400000", "app.crm.leads.stale-cron=-"})
@ActiveProfiles("test")
class CrmNotificationIT extends CrmScopeTestSupport {

    @MockBean EmailService emailService;
    @Autowired CrmNotificationService notificationService;
    @Autowired CrmNotificationEmailer emailer;
    @Autowired TransactionTemplate tx;

    private Long notifyOnce(User user, String key) {
        return tx.execute(s -> notificationService.notify(user.getId(), CrmNotificationService.LEAD_STALE, null,
                Map.of("country", "XX"), key));
    }

    private long countByKey(String key) {
        return jdbc.queryForObject("SELECT count(*) FROM crm_notifications WHERE dedupe_key = ?", Long.class, key);
    }

    @Test
    @DisplayName("Cùng dedupe_key chỉ tạo một thông báo; lần hai trả null")
    void dedupe() {
        User u = user("A", UserRole.SYSTEM_SALES);
        String key = "test-dedupe-" + uid();

        assertNotNull(notifyOnce(u, key));
        assertNull(notifyOnce(u, key));

        assertEquals(1, countByKey(key));
    }

    @Test
    @DisplayName("Chỉ chủ thông báo đọc được: danh sách của người khác không có nó, đánh dấu đã đọc id người khác không đổi gì")
    void onlyOwnerReads() {
        User a = user("A", UserRole.SYSTEM_SALES);
        User b = user("B", UserRole.SYSTEM_SALES);
        Long id = notifyOnce(a, "test-owner-" + uid());

        assertEquals(0, notificationService.list(b.getId(), 0, 20).items().size());
        assertEquals(1, notificationService.list(a.getId(), 0, 20).items().size());

        assertEquals(0, notificationService.markRead(b.getId(), List.of(id)), "B không đánh dấu được thông báo của A");
        assertEquals(1, notificationService.unread(a.getId()));

        assertEquals(1, notificationService.markRead(a.getId(), List.of(id)));
        assertEquals(0, notificationService.unread(a.getId()));
    }

    @Test
    @DisplayName("Email LEAD_ASSIGNED gửi đúng một lần dù listener chạy lại; loại khác không gửi email")
    void emailSentOnce() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "NF", UserRole.SYSTEM_SALES, false);
        Integer id = contactService.create(new CreateContact("nt-" + uid() + "@example.com", "TT " + uid(), "Lan", null, null, "NF",
                "test")).id();
        Long notificationId = jdbc.queryForObject("SELECT id FROM crm_notifications WHERE user_id = ? AND contact_id = ? AND type = 'LEAD_ASSIGNED'",
                Long.class, rep.getId(), id);

        // Lần gửi đầu đã chạy sau commit của chính lần giao. Chạy lại listener như khi sự kiện bị phát hai lần.
        emailer.onCreated(new CrmNotificationService.Created(notificationId, rep.getId(), CrmNotificationService.LEAD_ASSIGNED));

        verify(emailService, times(1)).sendEmail(eq(rep.getEmail()), anyString(), anyString());

        Long stale = notifyOnce(rep, "test-noemail-" + uid());
        emailer.onCreated(new CrmNotificationService.Created(stale, rep.getId(), CrmNotificationService.LEAD_STALE));
        verify(emailService, times(1)).sendEmail(eq(rep.getEmail()), anyString(), anyString());
    }

    @Test
    @DisplayName("notify ngoài transaction bị từ chối (MANDATORY): thông báo luôn cùng transaction với sự kiện")
    void requiresTransaction() {
        User u = user("A", UserRole.SYSTEM_SALES);
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class,
                () -> notificationService.notify(u.getId(), CrmNotificationService.LEAD_STALE, null, Map.of(), "x-" + uid()));
        verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
    }
}
