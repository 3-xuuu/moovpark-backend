package com.moovpark.moovparkbackend.services.crm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Gửi Web Push cho các thông báo CRM quan trọng, sau khi transaction commit và trên executor riêng.
 *
 * <p>Chỉ gửi loại nằm trong cấu hình. Nội dung ngắn, không chứa dữ liệu khách; thiết bị không đăng ký thì bỏ qua.</p>
 */
@Slf4j
@Component
public class CrmPushNotifier {

    private final CrmPushService pushService;
    private final List<String> events;
    private final String webBaseUrl;

    public CrmPushNotifier(CrmPushService pushService,
                           @Value("${app.crm.push.events:LEAD_ASSIGNED,CUSTOMER_REPLIED,SLA_BREACHED,QUOTE_APPROVAL_NEEDED,COMMISSION_PAID}") String events,
                           @Value("${app.crm.push.web-base-url:https://moovpark.com}") String webBaseUrl) {
        this.pushService = pushService;
        this.events = parseEvents(events);
        this.webBaseUrl = webBaseUrl;
    }

    @Async("crmNotifyExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreated(CrmNotificationService.Created event) {
        if (event == null || !events.contains(event.type())) return;
        try {
            pushService.sendToUser(event.userId(), label(event.type()), "Open the CRM for details.",
                    linkFor(event.type()), "crm-" + event.notificationId());
        } catch (RuntimeException ex) {
            log.warn("[CRM-PUSH] thông báo {} lỗi: {}", event.type(), ex.getClass().getSimpleName());
        }
    }

    private String linkFor(String type) {
        String base = webBaseUrl == null || webBaseUrl.isBlank() ? "" : webBaseUrl.replaceAll("/+$", "");
        return switch (type) {
            case CrmNotificationService.CUSTOMER_REPLIED -> base + "/admin/crm/inbox";
            case CrmNotificationService.SLA_BREACHED, CrmNotificationService.SLA_WARNING ->
                    base + "/admin/crm/contacts?sla=BREACHED&tab=all";
            case CrmNotificationService.QUOTE_APPROVAL_NEEDED -> base + "/admin/crm/quotes";
            case "COMMISSION_PAID" -> base + "/admin/crm/my-revenue";
            default -> base + "/admin/crm/today";
        };
    }

    private static String label(String type) {
        return switch (type) {
            case CrmNotificationService.LEAD_ASSIGNED -> "New lead assigned";
            case CrmNotificationService.CUSTOMER_REPLIED -> "Customer replied";
            case CrmNotificationService.SLA_BREACHED -> "SLA breached";
            case CrmNotificationService.SLA_WARNING -> "SLA warning";
            case CrmNotificationService.QUOTE_APPROVAL_NEEDED -> "Quote needs approval";
            case "COMMISSION_PAID" -> "Commission paid";
            default -> type;
        };
    }

    private static List<String> parseEvents(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        List<String> out = new ArrayList<>();
        Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(s -> s.toUpperCase(Locale.ROOT)).forEach(out::add);
        return List.copyOf(out);
    }
}
