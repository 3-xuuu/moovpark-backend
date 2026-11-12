package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.integration.webhook.CrmWebhookClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Thông báo ngoài: lọc loại, tạo link, không gửi khi tắt/thiếu URL. */
class CrmExternalNotifierTest {

    private static final String EVENTS = "LEAD_ASSIGNED,CUSTOMER_REPLIED,SLA_BREACHED,QUOTE_APPROVAL_NEEDED,COMMISSION_PAID";

    private static final class FakeClient implements CrmWebhookClient {
        final List<String> texts = new ArrayList<>();
        final List<String> urls = new ArrayList<>();

        @Override
        public void post(String url, String text) {
            urls.add(url);
            texts.add(text);
        }
    }

    private static CrmExternalNotifier notifier(FakeClient client, boolean enabled, String url, String events) {
        return new CrmExternalNotifier(client, enabled, "slack", url, events, "https://crm.example");
    }

    @Test
    @DisplayName("Loại trong danh sách: gửi đúng text + link; không chứa dữ liệu khách")
    void sendsConfiguredEvent() {
        var client = new FakeClient();
        notifier(client, true, "https://hooks.example/1", EVENTS)
                .onCreated(new CrmNotificationService.Created(10L, 2, CrmNotificationService.CUSTOMER_REPLIED));

        assertEquals(1, client.texts.size());
        assertTrue(client.texts.get(0).contains("Customer replied"));
        assertTrue(client.texts.get(0).contains("https://crm.example/admin/crm/inbox"));
        assertEquals("https://hooks.example/1", client.urls.get(0));
    }

    @Test
    @DisplayName("Tắt cờ, thiếu URL hoặc loại không cấu hình: không gọi webhook")
    void skipsWhenDisabledOrNotConfigured() {
        var a = new FakeClient();
        notifier(a, false, "https://hooks.example/1", EVENTS)
                .onCreated(new CrmNotificationService.Created(1L, 1, CrmNotificationService.LEAD_ASSIGNED));
        assertTrue(a.texts.isEmpty());

        var b = new FakeClient();
        notifier(b, true, "", EVENTS)
                .onCreated(new CrmNotificationService.Created(1L, 1, CrmNotificationService.LEAD_ASSIGNED));
        assertTrue(b.texts.isEmpty());

        var c = new FakeClient();
        notifier(c, true, "https://hooks.example/1", "SLA_BREACHED")
                .onCreated(new CrmNotificationService.Created(1L, 1, CrmNotificationService.LEAD_ASSIGNED));
        assertTrue(c.texts.isEmpty());
    }

    @Test
    @DisplayName("Trạng thái không trả URL webhook; báo đã cấu hình khi có URL")
    void statusHidesUrl() {
        var s = notifier(new FakeClient(), true, "https://hooks.example/secret", EVENTS).status();
        assertTrue(s.enabled());
        assertTrue(s.configured());
        assertEquals("slack", s.provider());
        assertTrue(s.events().contains("LEAD_ASSIGNED"));
        assertFalse(s.toString().contains("secret"));
    }
}
