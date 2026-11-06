package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmNotificationRepository;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Gửi email ngay cho thông báo LEAD_ASSIGNED, bằng mail hệ thống của app (không phải Resend của chiến dịch), theo ngôn ngữ
 * người nhận.
 *
 * <p>WHY AFTER_COMMIT: chỉ gửi khi lần gán đã chắc chắn được ghi; rollback thì không có thư nào. WHY chiếm
 * {@code emailed_at} trước khi gửi: listener hay job chạy lại vẫn gửi đúng một thư (UPDATE có điều kiện trả 0 cho bên thua).
 * Đổi lại, nếu gửi lỗi sau khi chiếm thì thư đó mất; chuông trong app vẫn còn nên chấp nhận.</p>
 *
 * <p>Thư KHÔNG chứa tên, email hay SĐT khách: chỉ nước và đường dẫn vào hồ sơ.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrmNotificationEmailer {

    private final CrmNotificationRepository notificationRepository;
    private final CrmUserSettingsRepository settingsRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final CrmMessageRepository messageRepository;
    private final CrmViewerZone viewerZone;
    private final StaffTerritoryRepository territoryRepository;

    @Value("${app.crm.leads.web-base-url:https://moovpark.com}")
    private String webBaseUrl;

    /**
     * Hoãn email thông báo khi người nhận ngoài giờ làm việc. Mặc định BẬT. Test tắt để không phụ thuộc giờ chạy test; test của
     * tính năng này bật lại và truyền giờ cố định vào {@link #onCreated(CrmNotificationService.Created, Instant)}.
     */
    @Value("${app.crm.notifications.defer-off-hours:true}")
    private boolean deferOffHours;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private JsonNode payloadOf(String payload) {
        try {
            return payload == null ? objectMapper.createObjectNode() : objectMapper.readTree(payload);
        } catch (JsonProcessingException e) {
            return objectMapper.createObjectNode();
        }
    }

    /**
     * Có bản tóm tắt sáng nào sẽ gửi cho người này không. Chỉ khi có thì mới được hoãn email vào đó: người không nhận tóm tắt
     * (đã tắt, hoặc không phải sales lẫn giám đốc nước, ví dụ admin duyệt báo giá) mà bị hoãn thì email mất vĩnh viễn.
     * Phải khớp với tập người nhận của {@code CrmReminderService.sendDigests}.
     */
    private boolean digestWillRun(com.moovpark.moovparkbackend.models.User user, com.moovpark.moovparkbackend.models.CrmUserSettings settings) {
        if (settings != null && CrmReminderService.hasToken(settings.getNotificationPrefs(), CrmReminderService.DIGEST_OFF)) return false;
        if (user.getRoles().contains(com.moovpark.moovparkbackend.models.enums.UserRole.SYSTEM_SALES)) return true;
        return territoryRepository.findByUserId(user.getId().longValue()).stream().anyMatch(t -> t.isManager());
    }

    /** Một dòng của tóm tắt; dòng bằng 0 bỏ đi cho thư gọn. */
    private static String line(String label, long n) {
        return n == 0 ? "" : "<li>" + label + ": <b>" + n + "</b></li>";
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onCreated(CrmNotificationService.Created event) {
        onCreated(event, Instant.now());
    }

    /**
     * Như trên với mốc "bây giờ" truyền vào: quyết định hoãn theo giờ làm việc cần kiểm được ở giờ cố định. Có
     * {@code @Transactional} riêng để người gọi trực tiếp (test) có transaction; đường listener đã chạy trong transaction
     * của {@link #onCreated(CrmNotificationService.Created)} nên chú thích này không tạo transaction thứ hai.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onCreated(CrmNotificationService.Created event, Instant now) {
        boolean assigned = CrmNotificationService.LEAD_ASSIGNED.equals(event.type());
        boolean digest = CrmNotificationService.DAILY_DIGEST.equals(event.type());
        boolean slaWarning = CrmNotificationService.SLA_WARNING.equals(event.type());
        boolean slaBreached = CrmNotificationService.SLA_BREACHED.equals(event.type());
        boolean quoteApproval = CrmNotificationService.QUOTE_APPROVAL_NEEDED.equals(event.type());
        boolean replied = CrmNotificationService.CUSTOMER_REPLIED.equals(event.type());
        boolean teamCreated = CrmNotificationService.TEAM_MEMBER_CREATED.equals(event.type());
        if (!assigned && !digest && !slaWarning && !slaBreached && !quoteApproval && !replied && !teamCreated) {
            return;
        }
        try {
            var user = userRepository.findById(event.userId()).orElse(null);
            var notification = notificationRepository.findById(event.notificationId()).orElse(null);
            if (user == null || notification == null || user.getEmail() == null || !user.isEnabled()) {
                return;
            }
            // Báo có thư trả lời: tuỳ chọn của từng sales. OFF thì không gửi và cũng không "giành" thông báo.
            var settings = settingsRepository.findById(user.getId()).orElse(null);
            String replyCopy = settings == null ? "NOTIFY" : settings.getReplyCopy();
            if (replied && "OFF".equals(replyCopy)) {
                return;
            }
            // Ngoài giờ làm việc của người nhận (đêm, cuối tuần, ngày lễ nước họ): hoãn email, gộp vào tóm tắt sáng. Chuông trong app
            // đã báo ngay lúc tạo. Tóm tắt không hoãn (nó chính là chỗ gom), và người chọn "luôn gửi ngay" thì bỏ qua việc hoãn.
            if (deferOffHours && !digest
                    && !CrmReminderService.hasToken(settings == null ? null : settings.getNotificationPrefs(), CrmReminderService.ALWAYS_EMAIL)
                    && digestWillRun(user, settings)
                    && !viewerZone.isWorkingNow(user.getId(), now)) {
                notificationRepository.markDeferred(event.notificationId(), LocalDateTime.now());
                return;
            }
            if (notificationRepository.claimEmail(event.notificationId(), LocalDateTime.now()) == 0) {
                return;
            }
            boolean vi = settings == null || settings.getLocale() == null || settings.getLocale().toLowerCase().startsWith("vi");
            String subject;
            String body;
            if (digest) {
                String link = HtmlUtils.htmlEscape(webBaseUrl + "/admin/crm/today");
                JsonNode p = payloadOf(notification.getPayload());
                String items = (vi
                        ? line("Việc quá hạn", p.path("overdue").asLong()) + line("Việc hôm nay", p.path("dueToday").asLong())
                        + line("Lead chờ nhận", p.path("leadsPending").asLong()) + line("Thư chưa đọc", p.path("inboxUnread").asLong())
                        + line("Lead mới giao ngoài giờ", p.path("deferredLeads").asLong()) + line("Cảnh báo SLA ngoài giờ", p.path("deferredSla").asLong())
                        + line("Báo giá chờ duyệt ngoài giờ", p.path("deferredQuotes").asLong()) + line("Khách trả lời ngoài giờ", p.path("deferredReplies").asLong())
                        + line("Khách quá SLA ở nước bạn quản", p.path("teamBreached").asLong()) + line("Lead đang chờ nhận ở nước bạn quản", p.path("teamPending").asLong())
                        : line("Overdue tasks", p.path("overdue").asLong()) + line("Due today", p.path("dueToday").asLong())
                        + line("Leads waiting", p.path("leadsPending").asLong()) + line("Unread replies", p.path("inboxUnread").asLong())
                        + line("New leads assigned off-hours", p.path("deferredLeads").asLong()) + line("SLA alerts off-hours", p.path("deferredSla").asLong())
                        + line("Quotes awaiting approval off-hours", p.path("deferredQuotes").asLong()) + line("Customer replies off-hours", p.path("deferredReplies").asLong())
                        + line("Contacts past SLA in your countries", p.path("teamBreached").asLong()) + line("Leads waiting in your countries", p.path("teamPending").asLong()));
                subject = vi ? "Hôm nay bạn có việc cần làm trong CRM" : "Your CRM day at a glance";
                body = "<p>" + (vi ? "Tóm tắt buổi sáng của bạn:" : "Your morning summary:") + "</p><ul>" + items + "</ul>"
                        + "<p><a href=\"" + link + "\">" + (vi ? "Mở Hôm nay" : "Open Today") + "</a></p>";
            } else if (slaWarning || slaBreached) {
                JsonNode p = payloadOf(notification.getPayload());
                int count = Math.max(1, p.path("count").asInt(1));
                String link = count == 1 && notification.getContactId() != null
                        ? HtmlUtils.htmlEscape(webBaseUrl + "/admin/crm/contacts/" + notification.getContactId())
                        : HtmlUtils.htmlEscape(webBaseUrl + (slaBreached
                        ? "/admin/crm/contacts?sla=BREACHED&tab=all" : "/admin/crm/contacts?tab=all"));
                subject = slaBreached
                        ? (vi ? "CRM: " + count + " khách đã quá hạn phản hồi" : "CRM: " + count + " contacts are past their response SLA")
                        : (vi ? "CRM: " + count + " khách sắp quá hạn phản hồi" : "CRM: " + count + " contacts are close to their response SLA");
                body = (slaBreached
                        ? (vi ? "<p>" + count + " khách trong nước bạn quản lý đã quá hạn phản hồi SLA. Hãy kiểm tra và nhắc người phụ trách.</p>"
                        : "<p>" + count + " contacts in a country you manage are past their response SLA. Check them and follow up with the owner.</p>")
                        : (vi ? "<p>" + count + " khách trong nước bạn quản lý sắp tới hạn phản hồi SLA.</p>"
                        : "<p>" + count + " contacts in a country you manage are close to their response SLA.</p>"))
                        + "<p><a href=\"" + link + "\">" + (vi ? "Mở danh sách" : "Open the list") + "</a></p>";
            } else if (quoteApproval) {
                JsonNode p = payloadOf(notification.getPayload());
                String quoteNo = p.path("quoteNo").asText("");
                String level = p.path("level").asText("");
                String discount = p.path("discountPct").asText("");
                String link = HtmlUtils.htmlEscape(webBaseUrl + "/admin/crm/quotes/" + p.path("quoteId").asInt());
                subject = vi ? "CRM: báo giá " + quoteNo + " cần bạn duyệt" : "CRM: quote " + quoteNo + " needs your approval";
                body = (vi
                        ? "<p>Báo giá <b>" + HtmlUtils.htmlEscape(quoteNo) + "</b> đang chờ duyệt cấp " + HtmlUtils.htmlEscape(level)
                        + " với chiết khấu " + HtmlUtils.htmlEscape(discount) + "%.</p>"
                        : "<p>Quote <b>" + HtmlUtils.htmlEscape(quoteNo) + "</b> is waiting for " + HtmlUtils.htmlEscape(level)
                        + " approval at " + HtmlUtils.htmlEscape(discount) + "% discount.</p>")
                        + "<p><a href=\"" + link + "\">" + (vi ? "Mở báo giá" : "Open the quote") + "</a></p>";
            } else if (teamCreated) {
                JsonNode p = payloadOf(notification.getPayload());
                String member = HtmlUtils.htmlEscape(p.path("memberName").asText(""));
                String director = HtmlUtils.htmlEscape(p.path("createdByName").asText(""));
                String country = HtmlUtils.htmlEscape(p.path("country").asText(""));
                String link = HtmlUtils.htmlEscape(webBaseUrl + "/admin/system/sales");
                subject = vi ? "CRM: giám đốc " + p.path("createdByName").asText("") + " vừa tạo tài khoản sales"
                        : "CRM: director " + p.path("createdByName").asText("") + " created a sales account";
                body = (vi
                        ? "<p><b>" + director + "</b> vừa tạo tài khoản sales <b>" + member + "</b> ở nước " + country
                        + ". Nếu không đúng, hãy khoá tài khoản này.</p>"
                        : "<p><b>" + director + "</b> created the sales account <b>" + member + "</b> in " + country
                        + ". If this is unexpected, lock the account.</p>")
                        + "<p><a href=\"" + link + "\">" + (vi ? "Mở danh sách sales" : "Open sales accounts") + "</a></p>";
            } else if (replied) {
                String link = HtmlUtils.htmlEscape(webBaseUrl + "/admin/crm/inbox");
                subject = vi ? "Khách vừa trả lời thư của bạn" : "A customer replied to your email";
                // FULL kèm đoạn đầu nội dung; NOTIFY chỉ có liên kết, không chứa dữ liệu khách trong hộp thư cá nhân.
                String excerpt = "";
                if ("FULL".equals(replyCopy)) {
                    Integer messageId = payloadOf(notification.getPayload()).path("messageId").asInt(0);
                    excerpt = messageId == 0 ? "" : messageRepository.findById(messageId).map(m -> m.getTextBody())
                            .filter(t -> t != null && !t.isBlank())
                            .map(t -> "<blockquote style=\"margin:12px 0;padding:8px 12px;border-left:3px solid #ccc;color:#444\">"
                                    + HtmlUtils.htmlEscape(t.length() > 600 ? t.substring(0, 600) + "…" : t).replace("\n", "<br>")
                                    + "</blockquote>").orElse("");
                }
                body = (vi ? "<p>Khách vừa trả lời thư bạn đã gửi. Hãy trả lời ngay trong CRM để thư được ghi lại đầy đủ (trả lời trực tiếp từ email này sẽ không vào CRM).</p>"
                        : "<p>A customer replied to your email. Reply inside the CRM so the conversation is recorded (replying from this email will not reach the CRM).</p>")
                        + excerpt + "<p><a href=\"" + link + "\">" + (vi ? "Mở hộp thư CRM" : "Open the CRM inbox") + "</a></p>";
            } else {
                String link = HtmlUtils.htmlEscape(webBaseUrl + "/admin/crm/contacts/" + notification.getContactId());
                subject = vi ? "Bạn có lead mới cần nhận" : "A new lead is waiting for you to accept";
                body = vi
                        ? "<p>Bạn vừa được giao một lead mới. Hãy nhận hoặc từ chối trong thời hạn để lead không bị chia lại.</p>"
                        + "<p><a href=\"" + link + "\">Mở lead</a></p>"
                        : "<p>A new lead was assigned to you. Accept or decline it in time, otherwise it is reassigned.</p>"
                        + "<p><a href=\"" + link + "\">Open the lead</a></p>";
            }
            emailService.sendEmail(user.getEmail(), subject, body);
        } catch (RuntimeException ex) {
            // Không để lỗi mail lan ra: lần gán đã commit, chuông trong app vẫn báo.
            log.warn("CRM lead email failed: {}", ex.getClass().getSimpleName());
        }
    }
}
