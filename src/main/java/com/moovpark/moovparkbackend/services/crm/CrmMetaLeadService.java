package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.config.CrmProperties;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmEvent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmEmailKind;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmEventRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertCommand;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertOutcome;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Lead Ads của page Moov → khách CRM (Phase E1).
 *
 * <p>Khác luồng tenant trong {@code MetaWebhookService}: page Moov không thuộc trung tâm nào và lead không đi vào
 * {@code leads} của tenant. Lead được {@code upsert} thẳng vào {@code crm_contacts} với nguồn {@code META_LEAD},
 * routing theo vùng và thông báo cho người phụ trách/giám đốc.</p>
 *
 * <p><b>Chống trùng:</b> mỗi {@code leadgen_id} chỉ xử lý một lần, khoá là {@code crm_events.svix_id =
 * "meta-lead:<leadgen_id>"}. Không dùng {@code sourceRefId} (int) vì id Meta là chuỗi và có thể vượt int.</p>
 *
 * <p><b>Không có email:</b> tạo địa chỉ giữ chỗ {@code meta-<leadgen_id>@meta.invalid} và đánh dấu
 * {@link CrmEmailKind#PLACEHOLDER}; đồng ý marketing luôn NOT_GIVEN nên không vào chiến dịch/chuỗi. Nếu SĐT khớp
 * đúng một khách thì điền vào chỗ trống thay vì tạo bản ghi thứ hai; khớp nhiều khách thì tạo mới và gắn thẻ để sale
 * rà lại.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmMetaLeadService {

    public static final String EVENT_TYPE = "meta.lead";
    public static final String IGNORED_EVENT_TYPE = "meta.lead.ignored";
    public static final String EVENT_KEY_PREFIX = "meta-lead:";
    /** SĐT khớp nhiều khách: tạo khách mới nhưng gắn thẻ để sale xác minh, tránh gộp nhầm hai người. */
    public static final String PHONE_AMBIGUOUS_TAG = "meta-lead-nghi-trung";

    private static final String DEFAULT_NAME = "Lead Meta";
    private static final String CONSENT_NOTE = "Meta Lead Ads — khách điền form, chưa đồng ý nhận bản tin";
    private static final int MAX_NAME = 255;
    private static final int MAX_PHONE = 40;
    private static final int MAX_EMAIL = 254;
    private static final int MAX_PROVINCE = 120;
    private static final int MAX_NOTE = 4_000;
    private static final int MAX_ERROR = 300;
    /**
     * Câu hỏi form có tên khoá nhạy cảm: không lưu giá trị vào {@code source_note} vì mọi nhân viên CRM đọc được mà
     * không qua màn "Hiện" có audit. Giữ tên câu hỏi để sale biết form hỏi gì, giá trị thành [đã ẩn].
     */
    private static final Pattern SENSITIVE_FIELD = Pattern.compile(
            "(?i)(e.?mail|phone|mobile|sdt|so.?dien.?thoai|dien.?thoai|address|dia.?chi|cccd|cmnd|can.?cuoc|"
                    + "passport|ho.?chieu|birth|dob|ngay.?sinh|sinh.?nhat|bank|tai.?khoan|ho.?ten|full.?name|"
                    + "first.?name|last.?name|contact.?name)");
    /**
     * Free-text câu hỏi tự do vẫn có thể chứa email/SĐT dù tên câu hỏi vô hại. Lược cả value khớp dạng này;
     * không cố đoán tên/địa chỉ vì sẽ làm mất câu trả lời hợp lệ.
     */
    private static final Pattern EMAIL_VALUE = Pattern.compile("(?i)[\\w.+-]+@[\\w.-]+\\.[a-z]{2,}");
    private static final Pattern PHONE_VALUE = Pattern.compile("(?<!\\d)(?:\\+?\\d[\\d\\s.-]{7,}\\d)(?!\\d)");

    private final MetaGraphClient meta;
    private final CrmProperties properties;
    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmEventRepository eventRepository;
    private final CrmRoutingService routingService;
    private final CrmNotificationService notificationService;
    private final CrmLeadConfig leadConfig;
    private final UserRepository userRepository;
    private final CrmManagers managers;
    private final CrmAuditService auditService;
    private final CrmSubdivisions subdivisions;
    private final ObjectMapper objectMapper;

    /** Lỗi gần nhất chỉ giữ trong bộ nhớ: đủ cho màn trạng thái vận hành, không ghi PII/token xuống DB. */
    private volatile String lastError;
    private volatile LocalDateTime lastErrorAt;
    /** Lần xử lý lead/subscribe thành công gần nhất. Giữ lastError cũ để admin biết đã từng lỗi gì. */
    private volatile LocalDateTime lastSuccessAt;

    public enum Outcome { APPLIED, DUPLICATE, IGNORED }

    /**
     * @param lastLeadAt       lần nhận lead Meta gần nhất (chỉ lead đã áp dụng, không tính bản ghi trùng/bỏ qua)
     * @param leads24h         số lead Meta đã áp dụng trong 24 giờ
     * @param lastError        lỗi gần nhất đã lược token + page ID, null nếu chưa lỗi từ lúc khởi động
     * @param lastSuccessAt    lần xử lý thành công gần nhất; null nếu chưa thành công từ lúc khởi động
     */
    public record Status(boolean enabled, boolean configured, String pageIdMasked, LocalDateTime lastLeadAt,
                         Integer lastLeadContactId, long leads24h, String lastError, LocalDateTime lastErrorAt,
                         LocalDateTime lastSuccessAt) {
    }

    public boolean enabled() {
        return properties.meta().enabled();
    }

    /** Page này có phải page Moov đang bật nhận lead CRM không. Page lạ vẫn đi luồng tenant như trước. */
    public boolean handlesPage(String pageId) {
        String configured = pageId();
        return enabled() && configured != null && !configured.isBlank()
                && pageId != null && configured.equals(pageId.trim());
    }

    /**
     * Nhận một {@code leadgen_id} từ webhook. Chữ ký đã được {@code MetaWebhookService} kiểm trước khi gọi đây.
     *
     * <p>Ngoại lệ được ghi lại rồi ném tiếp: MetaWebhookService nuốt lỗi từng entry để Meta vẫn nhận 200, còn
     * transaction ở đây rollback nên lần retry của Meta xử lý lại được (không mất lead vì lỗi Graph tạm thời).</p>
     */
    @Transactional
    public Outcome handle(String pageId, String leadgenId) {
        if (!handlesPage(pageId) || leadgenId == null || leadgenId.isBlank()) {
            return Outcome.IGNORED;
        }
        String leadgen = leadgenId.trim();
        String eventKey = EVENT_KEY_PREFIX + leadgen;
        if (eventRepository.existsBySvixId(eventKey)) {
            return Outcome.DUPLICATE;
        }
        try {
            requirePageCredentials();
            JsonNode lead = meta.fetchLead(leadgen, pageToken());
            return apply(leadgen, lead, eventKey);
        } catch (RuntimeException e) {
            recordError(e);
            throw e;
        }
    }

    /** Admin đăng ký field {@code leadgen} cho page Moov. Idempotent phía Meta; audit không chứa token. */
    @Transactional
    public Status subscribe(Integer actorUserId) {
        requirePageCredentials();
        try {
            meta.subscribePage(pageId(), pageToken(), "leadgen");
        } catch (RuntimeException e) {
            // Không trả message Graph thô: exception của RestTemplate có thể chứa URL kèm access_token.
            recordError(e);
            throw new BusinessException("CRM_META_SUBSCRIBE_FAILED",
                    "Không đăng ký được webhook Meta cho page " + maskPageId(pageId()) + ". Kiểm tra quyền/token rồi thử lại");
        }
        markSuccess();
        auditService.record(CrmAuditService.META_PAGE_SUBSCRIBED, actorUserId, null, null,
                Map.of("pageId", maskPageId(pageId()), "fields", "leadgen"));
        return status();
    }

    public Status status() {
        LocalDateTime lastLeadAt = null;
        Integer lastContactId = null;
        Optional<CrmEvent> last = eventRepository.findFirstByTypeOrderByOccurredAtDescIdDesc(EVENT_TYPE);
        if (last.isPresent()) {
            lastLeadAt = last.get().getOccurredAt();
            lastContactId = last.get().getContactId();
        }
        long leads24h = eventRepository.countByTypeAndOccurredAtAfter(EVENT_TYPE, LocalDateTime.now().minusHours(24));
        return new Status(enabled(), configured(), maskPageId(pageId()), lastLeadAt, lastContactId, leads24h,
                sanitizePageId(lastError), lastErrorAt, lastSuccessAt);
    }

    public boolean configured() {
        return notBlank(pageId()) && notBlank(rawPageToken()) && meta.isConfigured();
    }

    // ───────────────────────── xử lý một lead ─────────────────────────

    private Outcome apply(String leadgenId, JsonNode lead, String eventKey) {
        Parsed parsed = parse(lead);
        String country = CrmCountries.normalize(parsed.country());
        String effectiveCountry = country != null ? country : properties.defaultCountry();
        String email = cleanEmail(parsed.email());
        String phone = cap(trimToNull(parsed.phone()), MAX_PHONE);
        String province = cap(trimToNull(parsed.province()), MAX_PROVINCE);
        String name = cap(firstNonBlank(parsed.name(), DEFAULT_NAME), MAX_NAME);
        String sourceNote = sourceNote(parsed);

        Optional<CrmContact> known = email == null ? Optional.empty() : contactRepository.findByEmail(email);
        if (known.isPresent() && known.get().getErasedAt() != null) {
            saveEvent(eventKey, null, leadgenId, parsed, IGNORED_EVENT_TYPE);
            log.info("Meta lead: bỏ qua leadgen {} vì email thuộc khách đã xoá dữ liệu", leadgenId);
            return Outcome.IGNORED;
        }

        List<CrmContact> allPhoneMatches = phoneMatches(phone, effectiveCountry);
        boolean anyErasedPhone = allPhoneMatches.stream().anyMatch(c -> c.getErasedAt() != null);
        List<CrmContact> phoneMatches = allPhoneMatches.stream().filter(c -> c.getErasedAt() == null).toList();

        CrmContact contact;
        boolean created = false;

        if (email == null) {
            if (phoneMatches.isEmpty() && anyErasedPhone) {
                saveEvent(eventKey, null, leadgenId, parsed, IGNORED_EVENT_TYPE);
                log.info("Meta lead: bỏ qua leadgen {} vì SĐT thuộc khách đã xoá dữ liệu", leadgenId);
                return Outcome.IGNORED;
            }
            if (phoneMatches.size() == 1) {
                // SĐT đã có đúng một khách: điền chỗ trống, KHÔNG đổi nguồn/đồng ý của hồ sơ cũ.
                contact = fillBlanks(phoneMatches.get(0), name, phone, country, effectiveCountry, province, sourceNote, null);
            } else {
                boolean ambiguous = phoneMatches.size() > 1;
                String placeholder = placeholderEmail(leadgenId);
                UpsertOutcome outcome = contactService.upsert(new UpsertCommand(placeholder, null, name, phone,
                        province, country, CrmSource.META_LEAD, null, null, CONSENT_NOTE));
                contact = outcome.contact();
                created = outcome.created();
                contact.setEmailKind(CrmEmailKind.PLACEHOLDER);
                if (isBlank(contact.getSourceNote())) contact.setSourceNote(sourceNote);
                if (ambiguous) contact.getTags().add(PHONE_AMBIGUOUS_TAG);
                contact = contactRepository.save(contact);
            }
        } else if (known.isEmpty() && phoneMatches.size() == 1) {
            // Email mới nhưng SĐT đã thuộc đúng một khách: gộp vào hồ sơ đó thay vì tạo bản ghi thứ hai.
            // Nếu hồ sơ cũ đang là email giữ chỗ, nâng lên email thật luôn (không có endpoint đổi email riêng).
            contact = fillBlanks(phoneMatches.get(0), name, phone, country, effectiveCountry, province, sourceNote, email);
        } else if (known.isEmpty() && phoneMatches.isEmpty() && anyErasedPhone) {
            // SĐT thuộc khách đã xoá dữ liệu: không hồi sinh bằng email mới.
            saveEvent(eventKey, null, leadgenId, parsed, IGNORED_EVENT_TYPE);
            log.info("Meta lead: bỏ qua leadgen {} vì SĐT thuộc khách đã xoá dữ liệu", leadgenId);
            return Outcome.IGNORED;
        } else {
            UpsertOutcome outcome = contactService.upsert(new UpsertCommand(email, null, name, phone,
                    province, country, CrmSource.META_LEAD, null, null, CONSENT_NOTE));
            contact = outcome.contact();
            created = outcome.created();
            if (isBlank(contact.getSourceNote())) contact.setSourceNote(sourceNote);
            contact = contactRepository.save(contact);
        }

        // Khách trùng email/SĐT có thể đã tồn tại nhưng chưa có chủ: vẫn chia như lead mới.
        boolean routedNow = routingService.routeNew(contact);
        notify(contact, leadgenId, created, routedNow);
        saveEvent(eventKey, contact.getId(), leadgenId, parsed, EVENT_TYPE);
        markSuccess();

        log.info("Meta lead: nhận leadgen {} thành khách {} (nguồn META_LEAD, tạo mới={})",
                leadgenId, contact.getId(), created);
        return Outcome.APPLIED;
    }

    private CrmContact fillBlanks(CrmContact c, String name, String phone, String country, String effectiveCountry,
                                  String province, String note, String newEmail) {
        if (isBlank(c.getContactName())) c.setContactName(name);
        if (isBlank(c.getPhone())) c.setPhone(phone);
        if (isBlank(c.getProvince())) c.setProvince(province);
        if (isBlank(c.getCountry())) c.setCountry(country != null ? country : effectiveCountry);
        c.setCountry(CrmCountries.normalizeOrDefault(c.getCountry(), effectiveCountry));
        c.setSubdivisionCode(subdivisions.resolve(c.getCountry(), c.getProvince()));
        if (isBlank(c.getSourceNote())) c.setSourceNote(note);
        // Email giả chỉ là chỗ giữ; khách vừa cung cấp email thật thì nâng cấp, @PreUpdate tính lại email_hash.
        if (newEmail != null && c.getEmailKind() == CrmEmailKind.PLACEHOLDER) {
            c.setEmail(newEmail);
            c.setEmailKind(CrmEmailKind.REAL);
            auditService.record(CrmAuditService.META_LEAD_EMAIL_UPGRADED, null, c.getId(), null,
                    Map.of("source", CrmSource.META_LEAD.name()));
        }
        c.setPhoneHash(CrmContactService.phoneHash(c.getPhone(), c.getCountry()));
        return contactRepository.save(c);
    }

    private void notify(CrmContact contact, String leadgenId, boolean created, boolean routedNow) {
        if (contact.getOwnerUserId() == null) {
            notifyUnassigned(contact, leadgenId);
            return;
        }
        // Phase L bật: CrmAssignmentService đã báo LEAD_ASSIGNED khi tạo lượt PENDING. Chỉ báo thêm ở chế độ gán
        // trực tiếp (Phase L tắt), nếu không mỗi lead sẽ có hai thông báo cùng nghĩa.
        if (!leadConfig.enabled() && (created || routedNow)) {
            notificationService.notify(contact.getOwnerUserId(), CrmNotificationService.LEAD_ASSIGNED,
                    contact.getId(), Map.of("country", String.valueOf(contact.getCountry()), "attempt", 1),
                    EVENT_KEY_PREFIX + leadgenId + ":assigned");
        }
    }

    private void notifyUnassigned(CrmContact contact, String leadgenId) {
        Set<Integer> recipients = new LinkedHashSet<>();
        userRepository.findByRole(UserRole.SYSTEM_MARKETING).stream()
                .filter(User::isEnabled).forEach(u -> recipients.add(u.getId()));
        recipients.addAll(managers.of(contact.getCountry(), null));
        if (recipients.isEmpty()) {
            return;
        }
        notificationService.notifyAll(recipients, CrmNotificationService.LEAD_CREATED, contact.getId(),
                Map.of("source", CrmSource.META_LEAD.name(), "country", String.valueOf(contact.getCountry())),
                EVENT_KEY_PREFIX + leadgenId + ":created");
    }

    // ───────────────────────── map field_data ─────────────────────────

    private record Parsed(String name, String phone, String email, String country, String province,
                          String formId, String campaign, String adId, String platform, List<String> extras) {
    }

    /**
     * Map các câu hỏi chuẩn của Meta; mọi câu còn lại (form tự đặt) vào {@code sourceNote} để sale không mất câu trả
     * lời. Không log giá trị vì có thể là tên/SĐT.
     */
    private Parsed parse(JsonNode lead) {
        String fullName = null, first = null, last = null, phone = null, email = null, country = null, province = null;
        List<String> extras = new ArrayList<>();
        for (JsonNode f : lead.path("field_data")) {
            String key = f.path("name").asText("");
            String lower = key.toLowerCase(Locale.ROOT);
            String value = values(f);
            if (value == null) continue;
            switch (lower) {
                case "full_name", "name" -> fullName = value;
                case "first_name" -> first = value;
                case "last_name" -> last = value;
                case "phone_number", "phone" -> phone = value;
                case "email", "email_address" -> email = value;
                case "country", "country_code", "country_name" -> country = value;
                case "province", "state", "city" -> province = value;
                default -> extras.add(key + ": " + redactField(key, value));
            }
        }
        String name = fullName;
        if (isBlank(name)) name = join(first, last);
        return new Parsed(name, phone, email, country, province,
                lead.path("form_id").asText(null), lead.path("campaign_name").asText(null),
                lead.path("ad_id").asText(null), lead.path("platform").asText(null), extras);
    }

    /**
     * Giá trị câu hỏi có khoá nhạy cảm không lưu thô vào note; chỉ giữ tên câu hỏi. Khoá tiếng Việt được bỏ dấu
     * (NFD + {@code đ→d}) trước khi so, nếu không "Số điện thoại"/"Họ tên" sẽ lọt qua regex ASCII.
     */
    private static String redactField(String key, String value) {
        String normalized = normalizeKey(key);
        if (SENSITIVE_FIELD.matcher(normalized).find()
                || EMAIL_VALUE.matcher(value).find()
                || PHONE_VALUE.matcher(value).find()) {
            return "[đã ẩn]";
        }
        return value;
    }

    static String normalizeKey(String key) {
        if (key == null) return "";
        String lower = key.toLowerCase(Locale.ROOT);
        String ascii = Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return ascii.replace('đ', 'd');
    }

    private static String values(JsonNode field) {
        List<String> values = new ArrayList<>();
        for (JsonNode v : field.path("values")) {
            if (!v.asText("").isBlank()) values.add(v.asText());
        }
        return values.isEmpty() ? null : String.join(" | ", values);
    }

    private static String sourceNote(Parsed p) {
        StringBuilder sb = new StringBuilder("Lead Ads");
        append(sb, "form", p.formId());
        append(sb, "campaign", p.campaign());
        append(sb, "ad", p.adId());
        append(sb, "platform", p.platform());
        for (String extra : p.extras()) {
            sb.append('\n').append(extra);
        }
        return cap(sb.toString(), MAX_NOTE);
    }

    private static void append(StringBuilder sb, String label, String value) {
        if (value != null && !value.isBlank()) {
            sb.append(" · ").append(label).append(' ').append(value);
        }
    }

    // ───────────────────────── sự kiện & tiện ích ─────────────────────────

    private void saveEvent(String eventKey, Integer contactId, String leadgenId, Parsed parsed, String type) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("leadgenId", leadgenId);
        if (parsed.formId() != null) payload.put("formId", parsed.formId());
        if (parsed.campaign() != null) payload.put("campaign", parsed.campaign());
        if (parsed.adId() != null) payload.put("adId", parsed.adId());
        eventRepository.save(CrmEvent.builder()
                .svixId(eventKey)
                .type(type)
                .contactId(contactId)
                .payload(toJson(payload))
                .occurredAt(LocalDateTime.now())
                .build());
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được payload sự kiện Meta lead", e);
        }
    }

    private List<CrmContact> phoneMatches(String phone, String country) {
        String hash = CrmContactService.phoneHash(phone, country);
        return hash == null ? List.of() : contactRepository.findByPhoneHash(hash);
    }

    private static String placeholderEmail(String leadgenId) {
        String safe = leadgenId.replaceAll("[^0-9A-Za-z._-]", "");
        if (safe.isBlank()) safe = "unknown";
        String domain = "@meta.invalid";
        int maxLocal = MAX_EMAIL - domain.length();
        String local = "meta-" + safe;
        return (local.length() <= maxLocal ? local : local.substring(0, maxLocal)) + domain;
    }

    private String cleanEmail(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            String email = CrmContactService.normalizeEmail(raw);
            return email.length() <= MAX_EMAIL ? email : null;
        } catch (BusinessException invalid) {
            return null;
        }
    }

    private void requirePageCredentials() {
        if (!notBlank(pageId()) || !notBlank(rawPageToken())) {
            throw new BusinessException("CRM_META_NOT_CONFIGURED",
                    "Chưa cấu hình page-id/page-token cho Meta Lead Ads của CRM");
        }
        if (!meta.isConfigured()) {
            throw new BusinessException("CRM_META_NOT_CONFIGURED", "App Meta chưa cấu hình đủ app-id/app-secret/redirect-uri");
        }
    }

    private void recordError(RuntimeException e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        String token = rawPageToken();
        if (token != null && !token.isBlank()) {
            message = message.replace(token, "***");
            message = message.replace(URLEncoder.encode(token, StandardCharsets.UTF_8), "***");
        }
        // Query access_token có thể bị URL-encode khác kiểu trên: lược cả tham số, không chỉ đúng chuỗi token.
        message = message.replaceAll("(?i)(access_token=)[^&\\s\"']+", "$1***");
        message = sanitizePageId(message);
        lastError = message.length() <= MAX_ERROR ? message : message.substring(0, MAX_ERROR);
        lastErrorAt = LocalDateTime.now();
        log.warn("Meta lead: lỗi xử lý page {}: {}", maskPageId(pageId()), lastError);
    }

    private void markSuccess() {
        lastSuccessAt = LocalDateTime.now();
    }

    /** Không để status trả nguyên page ID khi exception Graph chứa URL/path. */
    private String sanitizePageId(String message) {
        String configured = pageId();
        if (message == null || configured == null || configured.isBlank()) {
            return message;
        }
        return message.replace(configured, maskPageId(configured));
    }

    private String pageId() {
        return trimToNull(properties.meta().pageId());
    }

    private String rawPageToken() {
        return trimToNull(properties.meta().pageToken());
    }

    private String pageToken() {
        return rawPageToken();
    }

    /** Không bao giờ trả nguyên id page ra API/log. */
    public static String maskPageId(String pageId) {
        if (pageId == null || pageId.isBlank()) return null;
        if (pageId.length() <= 8) return "****";
        return pageId.substring(0, 4) + "****" + pageId.substring(pageId.length() - 4);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }

    private static String join(String a, String b) {
        if (isBlank(a)) return b;
        if (isBlank(b)) return a;
        return (a + " " + b).trim();
    }

    private static String cap(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
