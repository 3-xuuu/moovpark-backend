package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.integration.webhook.CrmWebhookClient;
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
 * Đẩy thông báo CRM quan trọng ra webhook ngoài (Slack/Teams) sau khi transaction commit.
 *
 * <p>Chỉ gửi loại nằm trong danh sách cấu hình. Nội dung tối thiểu: loại thông báo + đường dẫn vào CRM; không gửi tên, email,
 * SĐT hay số tiền. Chạy trên executor riêng, lỗi webhook không ảnh hưởng request và không làm mất chuông trong app.</p>
 */
@Slf4j
@Component
public class CrmExternalNotifier {

    private final CrmWebhookClient client;
    private final boolean enabled;
    private final String provider;
    private final String webhookUrl;
    private final List<String> events;
    private final String webBaseUrl;

    public CrmExternalNotifier(CrmWebhookClient client,
                               @Value("${app.crm.notifications.external.enabled:false}") boolean enabled,
                               @Value("${app.crm.notifications.external.provider:slack}") String provider,
                               @Value("${app.crm.notifications.external.webhook-url:}") String webhookUrl,
                               @Value("${app.crm.notifications.external.events:LEAD_ASSIGNED,CUSTOMER_REPLIED,SLA_BREACHED,QUOTE_APPROVAL_NEEDED,COMMISSION_PAID}") String events,
                               @Value("${app.crm.notifications.external.web-base-url:https://moovpark.com}") String webBaseUrl) {
        this.client = client;
        this.enabled = enabled;
        this.provider = provider;
        this.webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
        this.events = parseEvents(events);
        this.webBaseUrl = webBaseUrl;
    }

    public record Status(boolean enabled, String provider, boolean configured, List<String> events) {
    }

    public Status status() {
        return new Status(enabled, provider, !webhookUrl.isBlank(), events);
    }

    /** Chạy sau commit, trên executor riêng: không chặn giao dịch và không gửi thông báo của giao dịch đã rollback. */
    @Async("crmNotifyExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreated(CrmNotificationService.Created event) {
        if (!enabled || webhookUrl.isBlank() || event == null || !events.contains(event.type())) return;
        client.post(webhookUrl, textFor(event.type()));
    }

    private String textFor(String type) {
        return "CRM · " + label(type) + "\n" + linkFor(type);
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
