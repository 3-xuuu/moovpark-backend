package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.integration.linkedin.LinkedInGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmEvent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmEventRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertCommand;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertOutcome;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * LinkedIn Lead Gen → khách CRM (Phase E5).
 *
 * <p>Webhook LinkedIn thường chỉ gửi id lead/form; service lấy nội dung qua {@link LinkedInGateway} theo URL mẫu cấu hình.
 * Nếu payload đã có sẵn email (test tay hoặc webhook tự viết) thì dùng luôn, không gọi mạng. Mỗi lead id chỉ xử lý một lần
 * bằng {@code crm_events.svix_id = "linkedin-lead:<id>"}.</p>
 *
 * <p>Không đoán danh tính khi thiếu email: bỏ qua và ghi event ignored. Lead LinkedIn B2B luôn có email trong form chuẩn;
 * thiếu email nghĩa là payload không đúng hoặc form không thu email — sale cần biết thay vì tạo khách không liên hệ được.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmLinkedInLeadService {

    public static final String EVENT_TYPE = "linkedin.lead";
    public static final String IGNORED_EVENT_TYPE = "linkedin.lead.ignored";
    public static final String EVENT_KEY_PREFIX = "linkedin-lead:";
    private static final String CONSENT_NOTE = "LinkedIn Lead Gen — khách điền form, chưa đồng ý nhận bản tin";
    private static final int MAX_NAME = 255;
    private static final int MAX_PHONE = 40;
    private static final int MAX_PROVINCE = 120;

    public enum Outcome { APPLIED, DUPLICATE, IGNORED }

    public record Status(boolean enabled, boolean configured, LocalDateTime lastLeadAt, Integer lastLeadContactId,
                         long leads24h, String lastError, LocalDateTime lastErrorAt, LocalDateTime lastSuccessAt) {}

    private final LinkedInGateway gateway;
    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmEventRepository eventRepository;
    private final CrmRoutingService routingService;
    private final CrmNotificationService notificationService;
    private final CrmManagers managers;
    private final UserRepository userRepository;
    private final CrmLeadConfig leadConfig;
    private final PlatformTransactionManager transactionManager;

    @Value("${app.crm.linkedin.enabled:false}")
    private boolean enabled;
    @Value("${app.crm.linkedin.webhook-secret:}")
    private String webhookSecret;

    private volatile String lastError;
    private volatile LocalDateTime lastErrorAt;
    private volatile LocalDateTime lastSuccessAt;

    public boolean enabled() {
        return enabled;
    }

    public boolean configured() {
        return enabled && webhookSecret != null && !webhookSecret.isBlank() && gateway.configured();
    }

    public Status status() {
        LocalDateTime lastAt = null;
        Integer contactId = null;
        Optional<CrmEvent> last = eventRepository.findFirstByTypeOrderByOccurredAtDescIdDesc(EVENT_TYPE);
        if (last.isPresent()) {
            lastAt = last.get().getOccurredAt();
            contactId = last.get().getContactId();
        }
        long leads24h = eventRepository.countByTypeAndOccurredAtAfter(EVENT_TYPE, LocalDateTime.now().minusHours(24));
        return new Status(enabled(), configured(), lastAt, contactId, leads24h, lastError, lastErrorAt, lastSuccessAt);
    }

    public Outcome handle(JsonNode payload) {
        if (!enabled()) return Outcome.IGNORED;
        String leadId = first(payload, "leadId", "lead_id", "id", "leadResponseId");
        String formId = first(payload, "formId", "form_id", "leadFormId", "leadForm");
        if (leadId == null) {
            recordError("Webhook thiếu lead id");
            return Outcome.IGNORED;
        }
        String eventKey = EVENT_KEY_PREFIX + leadId;
        if (eventRepository.existsBySvixId(eventKey)) return Outcome.DUPLICATE;

        try {
            JsonNode lead = payload;
            Parsed parsed = parse(lead);
            if (parsed.email() == null) {
                // Gọi LinkedIn NGOÀI transaction: timeout mạng không được giữ connection/row lock.
                lead = gateway.fetchLead(leadId, formId);
                if (lead == null) {
                    recordError("LinkedIn không trả nội dung lead");
                    saveEvent(eventKey, null, IGNORED_EVENT_TYPE);
                    return Outcome.IGNORED;
                }
                parsed = parse(lead);
            }
            if (parsed.email() == null) {
                recordError("Lead LinkedIn thiếu email");
                saveEvent(eventKey, null, IGNORED_EVENT_TYPE);
                return Outcome.IGNORED;
            }
            Parsed finalParsed = parsed;
            return new TransactionTemplate(transactionManager).execute(s -> apply(leadId, formId, finalParsed, eventKey));
        } catch (RuntimeException ex) {
            recordError(ex.getClass().getSimpleName());
            throw ex;
        }
    }

    private Outcome apply(String leadId, String formId, Parsed parsed, String eventKey) {
        String email = parsed.email().trim().toLowerCase(Locale.ROOT);
        Optional<CrmContact> known = contactRepository.findByEmail(email);
        if (known.isPresent() && known.get().getErasedAt() != null) {
            saveEvent(eventKey, null, IGNORED_EVENT_TYPE);
            return Outcome.IGNORED;
        }
        String country = CrmCountries.normalize(parsed.country());
        String name = cap(firstNonBlank(parsed.name(), "Lead LinkedIn"), MAX_NAME);
        String center = cap(parsed.company(), MAX_NAME);
        String phone = cap(parsed.phone(), MAX_PHONE);
        String province = cap(parsed.province(), MAX_PROVINCE);
        String note = "LinkedIn Lead Gen" + (formId == null ? "" : " — form " + formId) + " — lead " + leadId;

        UpsertOutcome outcome = contactService.upsert(new UpsertCommand(email, center, name, phone, province, country,
                CrmSource.LINKEDIN_LEAD, null, null, CONSENT_NOTE));
        CrmContact contact = outcome.contact();
        contact.setEmailKind(com.moovpark.moovparkbackend.models.enums.CrmEmailKind.REAL);
        if (contact.getSourceNote() == null || contact.getSourceNote().isBlank()) contact.setSourceNote(note);
        contact = contactRepository.save(contact);

        boolean routedNow = routingService.routeNew(contact);
        notify(contact, leadId, outcome.created(), routedNow);
        saveEvent(eventKey, contact.getId(), EVENT_TYPE);
        markSuccess();
        log.info("[CRM-LINKEDIN] nhận lead {} thành khách {} (tạo mới={})", leadId, contact.getId(), outcome.created());
        return Outcome.APPLIED;
    }

    private void notify(CrmContact contact, String leadId, boolean created, boolean routedNow) {
        if (contact.getOwnerUserId() == null) {
            notifyUnassigned(contact, leadId);
            return;
        }
        // Phase L bật: assignment service đã báo LEAD_ASSIGNED khi tạo lượt PENDING. Chỉ báo thêm ở chế độ gán trực tiếp.
        if (!leadConfig.enabled() && (created || routedNow)) {
            notificationService.notify(contact.getOwnerUserId(), CrmNotificationService.LEAD_ASSIGNED, contact.getId(),
                    Map.of("country", String.valueOf(contact.getCountry()), "attempt", 1),
                    EVENT_KEY_PREFIX + leadId + ":assigned");
        }
    }

    private void notifyUnassigned(CrmContact contact, String leadId) {
        Set<Integer> recipients = new LinkedHashSet<>();
        userRepository.findByRole(UserRole.SYSTEM_MARKETING).stream().filter(User::isEnabled).forEach(u -> recipients.add(u.getId()));
        recipients.addAll(managers.of(contact.getCountry(), null));
        if (recipients.isEmpty()) return;
        notificationService.notifyAll(recipients, CrmNotificationService.LEAD_CREATED, contact.getId(),
                Map.of("source", CrmSource.LINKEDIN_LEAD.name(), "country", String.valueOf(contact.getCountry())),
                EVENT_KEY_PREFIX + leadId + ":created");
    }

    private void saveEvent(String key, Integer contactId, String type) {
        eventRepository.save(CrmEvent.builder().svixId(key).type(type).contactId(contactId)
                .payload("{\"type\":\"" + type + "\"}").occurredAt(LocalDateTime.now()).build());
    }

    private record Parsed(String name, String company, String email, String phone, String country, String province) {}

    /** Đọc trường ở root, trong {@code response} và trong mảng {@code answers} (câu hỏi tự do). */
    private static Parsed parse(JsonNode lead) {
        JsonNode response = lead.path("response");
        String email = firstAny(lead, "email", "emailAddress", "email_address");
        if (email == null) email = firstAny(response, "email", "emailAddress", "email_address");
        if (email == null) email = answer(lead, "email");
        String first = firstAny(lead, "firstName", "first_name");
        String last = firstAny(lead, "lastName", "last_name");
        if (first == null) first = firstAny(response, "firstName", "first_name");
        if (last == null) last = firstAny(response, "lastName", "last_name");
        String name = firstAny(lead, "fullName", "name");
        if (name == null) name = firstAny(response, "fullName", "name");
        if (name == null) name = join(first, last);
        String company = firstAny(lead, "companyName", "company", "organizationName", "organization");
        if (company == null) company = firstAny(response, "companyName", "company", "organizationName", "organization");
        if (company == null) company = answer(lead, "company");
        String phone = firstAny(lead, "phone", "phoneNumber", "mobile");
        if (phone == null) phone = firstAny(response, "phone", "phoneNumber", "mobile");
        if (phone == null) phone = answer(lead, "phone");
        String country = firstAny(lead, "country", "countryCode");
        if (country == null) country = firstAny(response, "country", "countryCode");
        String province = firstAny(lead, "province", "state", "city");
        if (province == null) province = firstAny(response, "province", "state", "city");
        return new Parsed(name, company, email, phone, country, province);
    }

    private static String answer(JsonNode lead, String needle) {
        for (JsonNode a : answers(lead, lead.path("answers"))) {
            String q = a.path("question").asText(a.path("name").asText("")).toLowerCase(Locale.ROOT);
            if (q.contains(needle)) {
                String v = a.path("answer").asText(null);
                if (v == null) v = a.path("value").asText(null);
                if (v != null && !v.isBlank()) return v.trim();
            }
        }
        return null;
    }

    private static JsonNode answers(JsonNode lead, JsonNode fallback) {
        JsonNode nested = lead.path("response").path("answers");
        return nested.isArray() ? nested : fallback;
    }

    private static String firstAny(JsonNode node, String... keys) {
        for (String key : keys) {
            String v = node.path(key).asText(null);
            if (v != null && !v.isBlank()) return v.trim();
        }
        return null;
    }

    private static String first(JsonNode node, String... keys) {
        return firstAny(node, keys);
    }

    private static String join(String a, String b) {
        String left = a == null ? "" : a.trim();
        String right = b == null ? "" : b.trim();
        return (left + " " + right).trim();
    }

    private static String firstNonBlank(String a, String b) {
        return a == null || a.isBlank() ? b : a;
    }

    private static String cap(String value, int max) {
        if (value == null || value.isBlank()) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }

    private void markSuccess() {
        lastSuccessAt = LocalDateTime.now();
    }

    private void recordError(String message) {
        lastError = message == null ? null : (message.length() <= 300 ? message : message.substring(0, 300));
        lastErrorAt = LocalDateTime.now();
    }
}
