package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.integration.webpush.CrmPushSender;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/** Web Push: đăng ký/huỷ subscription, gửi tới thiết bị, xoá endpoint chết. DB thật, sender giả. */
@SpringBootTest(properties = {"app.crm.push.enabled=true", "app.crm.reminders.enabled=false"})
@ActiveProfiles("test")
class CrmPushServiceIT extends CrmScopeTestSupport {

    @MockBean CrmPushSender sender;
    @Autowired CrmPushService pushService;

    @BeforeEach
    void senderReady() {
        when(sender.configured()).thenReturn(true);
    }

    @Test
    @DisplayName("Đăng ký endpoint: status đếm đúng; đăng ký lại cùng endpoint chuyển chủ; huỷ chỉ xoá của mình")
    void subscribeAndUnsubscribe() {
        User a = user("A", UserRole.SYSTEM_SALES);
        User b = user("B", UserRole.SYSTEM_SALES);
        String endpoint = "https://fcm.googleapis.com/wp/" + uid();

        pushService.subscribe(a.getId(), endpoint, "p256dh-key", "auth-secret", "JUnit");
        assertEquals(1, pushService.status(a.getId()).subscriptions());

        pushService.subscribe(b.getId(), endpoint, "p256dh-key-2", "auth-secret-2", "JUnit");
        assertEquals(0, pushService.status(a.getId()).subscriptions());
        assertEquals(1, pushService.status(b.getId()).subscriptions());

        pushService.unsubscribe(a.getId(), endpoint);
        assertEquals(1, pushService.status(b.getId()).subscriptions(), "người không sở hữu không xoá được endpoint của người khác");
        pushService.unsubscribe(b.getId(), endpoint);
        assertEquals(0, pushService.status(b.getId()).subscriptions());
    }

    @Test
    @DisplayName("Endpoint không phải https hoặc không thuộc nhà cung cấp push bị từ chối")
    void rejectsInsecureEndpoint() {
        User a = user("A", UserRole.SYSTEM_SALES);
        assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> pushService.subscribe(a.getId(), "http://fcm.googleapis.com/x", "p", "a", "JUnit"));
        assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> pushService.subscribe(a.getId(), "https://127.0.0.1/x", "p", "a", "JUnit"));
    }

    @Test
    @DisplayName("Gửi tới mọi thiết bị; endpoint chết (404/410) bị xoá khỏi DB")
    void sendsAndDropsDeadEndpoint() {
        User a = user("A", UserRole.SYSTEM_SALES);
        String live = "https://fcm.googleapis.com/wp/" + uid();
        String dead = "https://fcm.googleapis.com/wp/" + uid();
        pushService.subscribe(a.getId(), live, "p1", "a1", "JUnit");
        pushService.subscribe(a.getId(), dead, "p2", "a2", "JUnit");
        when(sender.send(anyString(), anyString(), anyString(), anyString())).thenAnswer(inv ->
                !dead.equals(inv.getArgument(0)));

        assertEquals(1, pushService.sendToUser(a.getId(), "Title", "Body", "/admin/crm/today", "tag"));
        assertEquals(1, pushService.status(a.getId()).subscriptions());
    }
}
