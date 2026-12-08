package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmForm;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmFormIdentityRule;
import com.moovpark.moovparkbackend.models.enums.CrmFormKind;
import com.moovpark.moovparkbackend.models.enums.CrmFormStatus;
import com.moovpark.moovparkbackend.repositories.CrmFormRepository;
import com.moovpark.moovparkbackend.repositories.CrmFormSubmissionRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Quản lý form CRM (Phase F): tạo, sửa, xuất bản, đóng, mở lại, nhân bản, lưu trữ. Người gọi là admin hoặc marketing (cổng ở
 * controller). Câu trả lời và số liệu theo phạm vi dữ liệu là việc của lát F1c.
 */
@Service
@RequiredArgsConstructor
public class CrmFormService {

    private static final Pattern SLUG = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");
    private static final Set<String> RESERVED_SLUGS = Set.of("new", "t", "admin", "api", "preview", "tickets");
    private static final Pattern TAG = Pattern.compile("^[a-z0-9][a-z0-9._:-]{0,59}$");
    private static final int MAX_TAGS = 20;
    private static final int MAX_NOTIFY_USERS = 20;

    private final CrmFormRepository forms;
    private final CrmFormSubmissionRepository submissions;
    private final UserRepository userRepository;
    private final CrmFormConfig config;
    private final CrmAuditService auditService;
    private final CrmFormEventService eventService;

    /** Dữ liệu sửa form. {@code version}: bản người sửa đang xem; lệch thì 409 để không đè lên người khác. */
    public record SaveRequest(String slug, CrmFormKind kind, String locale, String title, String description,
                              List<CrmFormFields.Field> fields, CrmFormIdentityRule identityRule, String defaultCountry,
                              Boolean inboxItem, String successMessage, String successRedirectUrl, LocalDateTime closesAt,
                              Integer maxResponses, Boolean onePerEmail, Boolean receiptEnabled, String receiptSubject,
                              String receiptBody, List<String> tags, List<Integer> notifyUserIds, Long version,
                              List<String> clear) {
        /** Dạng không có {@code clear}: giữ cho code và test gọi cũ. */
        public SaveRequest(String slug, CrmFormKind kind, String locale, String title, String description,
                           List<CrmFormFields.Field> fields, CrmFormIdentityRule identityRule, String defaultCountry,
                           Boolean inboxItem, String successMessage, String successRedirectUrl, LocalDateTime closesAt,
                           Integer maxResponses, Boolean onePerEmail, Boolean receiptEnabled, String receiptSubject,
                           String receiptBody, List<String> tags, List<Integer> notifyUserIds, Long version) {
            this(slug, kind, locale, title, description, fields, identityRule, defaultCountry, inboxItem, successMessage,
                    successRedirectUrl, closesAt, maxResponses, onePerEmail, receiptEnabled, receiptSubject, receiptBody, tags,
                    notifyUserIds, version, null);
        }
    }

    public record FormView(Integer id, String slug, CrmFormKind kind, CrmFormStatus status, String locale, String title,
                           String description, List<CrmFormFields.Field> fields, int fieldsVersion,
                           CrmFormIdentityRule identityRule, String defaultCountry, boolean inboxItem, String successMessage,
                           String successRedirectUrl, LocalDateTime closesAt, Integer maxResponses, boolean onePerEmail,
                           boolean receiptEnabled, String receiptSubject, String receiptBody, List<String> tags,
                           List<Integer> notifyUserIds, long submissionCount, LocalDateTime publishedAt,
                           LocalDateTime updatedAt, Long version, String publicUrl, CrmFormEventService.EventView event,
                           CrmFormTheme.Theme theme) {
    }

    private void requireEventsEnabled() {
        if (!config.eventsEnabled()) throw new BusinessException("CRM_FORM_EVENTS_DISABLED", "Chế độ sự kiện chưa bật");
    }

    public void requireEnabled() {
        if (!config.enabled()) throw new ResourceNotFoundException("Tính năng form chưa bật");
    }

    @Transactional(readOnly = true)
    public List<FormView> list() {
        requireEnabled();
        return forms.findByStatusNotOrderByUpdatedAtDesc(CrmFormStatus.ARCHIVED).stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public FormView get(Integer id) {
        requireEnabled();
        return view(require(id));
    }

    @Transactional
    public FormView create(SaveRequest r, Integer actorUserId) {
        requireEnabled();
        String title = requireTitle(r.title());
        CrmFormKind kind = r.kind() == null ? CrmFormKind.GENERIC : r.kind();
        if (kind == CrmFormKind.EVENT) requireEventsEnabled();
        CrmFormIdentityRule rule = r.identityRule() != null ? r.identityRule()
                : kind == CrmFormKind.EVENT ? CrmFormIdentityRule.EMAIL_REQUIRED : CrmFormIdentityRule.EMAIL_OR_PHONE;
        CrmForm form = CrmForm.builder().kind(kind).identityRule(rule).title(title).createdBy(actorUserId).updatedBy(actorUserId)
                .slug(uniqueSlug(r.slug() == null || r.slug().isBlank() ? title : r.slug(), r.slug() != null && !r.slug().isBlank()))
                .build();
        apply(form, r, true);
        if (kind == CrmFormKind.EVENT) eventService.applyDefaults(form);
        // Form mới có sẵn các câu hỏi thường gặp; marketing xoá hoặc đổi tuỳ ý (miễn còn cách nhận diện khách).
        List<CrmFormFields.Field> fields = r.fields() != null ? r.fields() : defaultFields(rule);
        form.setFields(CrmFormFields.toJson(CrmFormFields.validateDefinition(fields, rule == CrmFormIdentityRule.EMAIL_REQUIRED)));
        CrmForm saved = forms.save(form);
        auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, null, null, java.util.Map.of("formId", saved.getId(), "op", "CREATE"));
        return view(saved);
    }

    @Transactional
    public FormView update(Integer id, SaveRequest r, Integer actorUserId) {
        requireEnabled();
        CrmForm form = require(id);
        if (form.getStatus() == CrmFormStatus.ARCHIVED) throw new BusinessException("CRM_FORM_ARCHIVED", "Form đã lưu trữ, không sửa được");
        if (r.version() != null && !r.version().equals(form.getVersion())) {
            throw new ConflictException("CRM_FORM_VERSION", "Form vừa được người khác sửa. Tải lại rồi sửa tiếp");
        }
        if (r.slug() != null && !r.slug().equals(form.getSlug())) {
            // Link đã phát (email, QR in) không được đổi: chỉ đổi slug khi còn là bản nháp và chưa ai điền.
            if (form.getStatus() != CrmFormStatus.DRAFT) throw new BusinessException("CRM_FORM_SLUG_LOCKED", "Form đã xuất bản, không đổi được đường dẫn");
            form.setSlug(uniqueSlug(r.slug(), true));
        }
        if (r.kind() != null && r.kind() != form.getKind()) {
            if (form.getStatus() != CrmFormStatus.DRAFT) throw new BusinessException("CRM_FORM_KIND_LOCKED", "Không đổi được loại form đã xuất bản");
            if (r.kind() == CrmFormKind.EVENT) requireEventsEnabled();
            form.setKind(r.kind());
            if (r.kind() == CrmFormKind.EVENT) eventService.applyDefaults(form);
        }
        if (r.identityRule() != null) form.setIdentityRule(r.identityRule());
        if (r.title() != null) form.setTitle(requireTitle(r.title()));
        apply(form, r, false);
        // null trong JSON nghĩa là "giữ nguyên"; muốn gỡ hạn đóng hoặc trần lượt thì nêu tên ở clear.
        if (r.clear() != null) {
            if (r.clear().contains("closesAt")) form.setClosesAt(null);
            if (r.clear().contains("maxResponses")) form.setMaxResponses(null);
        }
        if (r.fields() != null) {
            List<CrmFormFields.Field> before = CrmFormFields.parse(form.getFields());
            List<CrmFormFields.Field> after = CrmFormFields.validateDefinition(r.fields(), form.getIdentityRule() == CrmFormIdentityRule.EMAIL_REQUIRED);
            if (submissions.countByFormId(id) > 0) CrmFormFields.requireTypesUnchanged(before, after);
            String json = CrmFormFields.toJson(after);
            if (!json.equals(form.getFields())) {
                form.setFields(json);
                form.setFieldsVersion(form.getFieldsVersion() + 1);
            }
        } else if (r.identityRule() != null) {
            // Đổi luật nhận diện thì câu hỏi hiện có phải còn thoả luật mới.
            CrmFormFields.validateDefinition(CrmFormFields.parse(form.getFields()), form.getIdentityRule() == CrmFormIdentityRule.EMAIL_REQUIRED);
        }
        form.setUpdatedBy(actorUserId);
        CrmForm saved = forms.save(form);
        auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, null, null, java.util.Map.of("formId", id, "op", "UPDATE"));
        return view(saved);
    }

    @Transactional
    public FormView publish(Integer id, Integer actorUserId) {
        requireEnabled();
        CrmForm form = require(id);
        if (form.getStatus() == CrmFormStatus.ARCHIVED) throw new BusinessException("CRM_FORM_ARCHIVED", "Form đã lưu trữ");
        // Kiểm lại định nghĩa: bản nháp có thể thiếu câu hỏi nhận diện khách.
        CrmFormFields.validateDefinition(CrmFormFields.parse(form.getFields()), form.getIdentityRule() == CrmFormIdentityRule.EMAIL_REQUIRED);
        if (form.getKind() == CrmFormKind.EVENT) {
            requireEventsEnabled();
            if (form.getEventLocation() == null && form.getEventOnlineUrl() == null) {
                throw new BusinessException("CRM_FORM_EVENT_PLACE_INVALID", "Cần địa điểm hoặc link tham dự online trước khi xuất bản");
            }
            if (eventService.ended(form)) {
                throw new BusinessException("CRM_FORM_EVENT_TIME_INVALID", "Sự kiện đã qua, đổi giờ bắt đầu trước khi xuất bản");
            }
        }
        if (form.getStatus() != CrmFormStatus.PUBLISHED) {
            form.setStatus(CrmFormStatus.PUBLISHED);
            if (form.getPublishedAt() == null) form.setPublishedAt(LocalDateTime.now());
        }
        return transition(form, actorUserId, "PUBLISH");
    }

    @Transactional
    public FormView close(Integer id, Integer actorUserId) {
        requireEnabled();
        CrmForm form = require(id);
        if (form.getStatus() == CrmFormStatus.PUBLISHED) form.setStatus(CrmFormStatus.CLOSED);
        return transition(form, actorUserId, "CLOSE");
    }

    @Transactional
    public FormView reopen(Integer id, Integer actorUserId) {
        requireEnabled();
        CrmForm form = require(id);
        if (form.getStatus() == CrmFormStatus.CLOSED) form.setStatus(CrmFormStatus.PUBLISHED);
        return transition(form, actorUserId, "REOPEN");
    }

    @Transactional
    public FormView duplicate(Integer id, Integer actorUserId) {
        requireEnabled();
        CrmForm src = require(id);
        CrmForm copy = CrmForm.builder().kind(src.getKind()).locale(src.getLocale()).title(cut(src.getTitle() + " (copy)", 200))
                .description(src.getDescription()).fields(src.getFields()).identityRule(src.getIdentityRule())
                .defaultCountry(src.getDefaultCountry()).inboxItem(src.isInboxItem()).successMessage(src.getSuccessMessage())
                .successRedirectUrl(src.getSuccessRedirectUrl()).maxResponses(src.getMaxResponses()).onePerEmail(src.isOnePerEmail())
                .receiptEnabled(src.isReceiptEnabled()).receiptSubject(src.getReceiptSubject()).receiptBody(src.getReceiptBody())
                .createdBy(actorUserId).updatedBy(actorUserId).slug(uniqueSlug(src.getSlug() + "-copy", false)).build();
        copy.setEventStartsAt(src.getEventStartsAt());
        copy.setEventEndsAt(src.getEventEndsAt());
        copy.setEventTimezone(src.getEventTimezone());
        copy.setEventLocation(src.getEventLocation());
        copy.setEventOnlineUrl(src.getEventOnlineUrl());
        copy.setCapacity(src.getCapacity());
        copy.setWaitlistEnabled(src.isWaitlistEnabled());
        copy.setReminderOffsetsMin(src.getReminderOffsetsMin());
        // Nhân bản mang theo giao diện: dựng sự kiện tiếp theo của cùng một thương hiệu chỉ cần đổi giờ và tên.
        copy.setThemeLogoUrl(src.getThemeLogoUrl());
        copy.setThemeCoverUrl(src.getThemeCoverUrl());
        copy.setThemeAccent(src.getThemeAccent());
        copy.setThemeBackground(src.getThemeBackground());
        copy.setThemeFooter(src.getThemeFooter());
        copy.getTags().addAll(src.getTags());
        copy.getNotifyUserIds().addAll(src.getNotifyUserIds());
        CrmForm saved = forms.save(copy);
        auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, null, null, java.util.Map.of("formId", saved.getId(), "op", "DUPLICATE", "from", id));
        return view(saved);
    }

    /** Bản nháp chưa ai điền thì xoá hẳn; còn lại lưu trữ (câu trả lời vẫn giữ để tra và xoá theo GDPR). */
    @Transactional
    public void archiveOrDelete(Integer id, Integer actorUserId) {
        requireEnabled();
        CrmForm form = require(id);
        boolean deletable = form.getStatus() == CrmFormStatus.DRAFT && submissions.countByFormId(id) == 0;
        if (deletable) {
            forms.delete(form);
        } else {
            form.setStatus(CrmFormStatus.ARCHIVED);
            forms.save(form);
        }
        auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, null, null, java.util.Map.of("formId", id, "op", deletable ? "DELETE" : "ARCHIVE"));
    }

    // ───────────────────────── nội bộ ─────────────────────────

    private FormView transition(CrmForm form, Integer actorUserId, String op) {
        form.setUpdatedBy(actorUserId);
        CrmForm saved = forms.save(form);
        auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, null, null, java.util.Map.of("formId", saved.getId(), "op", op));
        return view(saved);
    }

    CrmForm require(Integer id) {
        return forms.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy form " + id));
    }

    /** Các cài đặt dùng chung cho tạo và sửa. Trường null = giữ nguyên (khi sửa) hoặc mặc định (khi tạo). */
    private void apply(CrmForm form, SaveRequest r, boolean creating) {
        if (r.locale() != null) {
            String locale = r.locale().trim().toLowerCase(Locale.ROOT);
            if (!LanguageResolver.isSupportedLang(locale)) throw new BusinessException("CRM_FORM_LOCALE_INVALID", "Ngôn ngữ chưa hỗ trợ: " + locale);
            form.setLocale(locale);
        }
        if (r.description() != null) form.setDescription(blankToNull(cut(r.description().trim(), 5000)));
        if (r.defaultCountry() != null) {
            String raw = r.defaultCountry().trim();
            if (raw.isEmpty()) {
                form.setDefaultCountry(null);
            } else {
                String cc = CrmCountries.normalize(raw);
                if (cc == null) throw new BusinessException("CRM_FORM_COUNTRY_INVALID", "Nước mặc định phải là mã ISO-2");
                form.setDefaultCountry(cc);
            }
        }
        if (r.inboxItem() != null) form.setInboxItem(r.inboxItem());
        if (r.successMessage() != null) form.setSuccessMessage(blankToNull(cut(r.successMessage().trim(), 2000)));
        if (r.successRedirectUrl() != null) form.setSuccessRedirectUrl(validRedirect(r.successRedirectUrl()));
        if (creating || r.closesAt() != null) form.setClosesAt(r.closesAt());
        if (r.maxResponses() != null) {
            if (r.maxResponses() < 1) throw new BusinessException("CRM_FORM_MAX_INVALID", "Số lượt tối đa phải từ 1");
            form.setMaxResponses(r.maxResponses());
        }
        if (r.onePerEmail() != null) form.setOnePerEmail(r.onePerEmail());
        if (r.receiptEnabled() != null) form.setReceiptEnabled(r.receiptEnabled());
        if (r.receiptSubject() != null) form.setReceiptSubject(blankToNull(cut(r.receiptSubject().trim(), 200)));
        if (r.receiptBody() != null) form.setReceiptBody(blankToNull(cut(r.receiptBody().trim(), 3000)));
        if (form.isReceiptEnabled() && (form.getReceiptBody() == null)) {
            throw new BusinessException("CRM_FORM_RECEIPT_INVALID", "Bật thư biên nhận thì cần nội dung thư");
        }
        if (r.tags() != null) {
            Set<String> tags = new LinkedHashSet<>();
            for (String t : r.tags()) {
                String tag = t == null ? "" : t.trim().toLowerCase(Locale.ROOT);
                if (tag.isEmpty()) continue;
                if (!TAG.matcher(tag).matches()) throw new BusinessException("CRM_FORM_TAG_INVALID", "Tag không hợp lệ: " + tag);
                tags.add(tag);
            }
            if (tags.size() > MAX_TAGS) throw new BusinessException("CRM_FORM_TAG_INVALID", "Tối đa " + MAX_TAGS + " tag");
            form.getTags().clear();
            form.getTags().addAll(tags);
        }
        if (r.notifyUserIds() != null) {
            Set<Integer> ids = new LinkedHashSet<>(r.notifyUserIds());
            if (ids.size() > MAX_NOTIFY_USERS) throw new BusinessException("CRM_FORM_NOTIFY_INVALID", "Tối đa " + MAX_NOTIFY_USERS + " người nhận thông báo");
            for (User u : userRepository.findAllById(ids)) {
                if (!CrmAccess.isCrmUser(u)) throw new BusinessException("CRM_FORM_NOTIFY_INVALID", "Chỉ chọn nhân viên CRM làm người nhận thông báo");
            }
            if (userRepository.findAllById(ids).size() != ids.size()) throw new BusinessException("CRM_FORM_NOTIFY_INVALID", "Có người nhận thông báo không tồn tại");
            form.getNotifyUserIds().clear();
            form.getNotifyUserIds().addAll(ids);
        }
    }

    private static List<CrmFormFields.Field> defaultFields(CrmFormIdentityRule rule) {
        boolean emailRequired = rule == CrmFormIdentityRule.EMAIL_REQUIRED;
        return List.of(
                new CrmFormFields.Field("name", CrmFormFields.Type.SHORT_TEXT, "Full name", null, true, CrmFormFields.Target.CONTACT_NAME, List.of()),
                new CrmFormFields.Field("email", CrmFormFields.Type.EMAIL, "Email", null, emailRequired, CrmFormFields.Target.EMAIL, List.of()),
                new CrmFormFields.Field("phone", CrmFormFields.Type.PHONE, "Phone", null, false, CrmFormFields.Target.PHONE, List.of()),
                new CrmFormFields.Field("center", CrmFormFields.Type.SHORT_TEXT, "Center name", null, false, CrmFormFields.Target.CENTER_NAME, List.of()),
                new CrmFormFields.Field("country", CrmFormFields.Type.COUNTRY, "Country", null, false, CrmFormFields.Target.COUNTRY, List.of()));
    }

    private String uniqueSlug(String source, boolean explicit) {
        String base = slugify(source);
        if (base.length() < 3) base = "form-" + base;
        if (base.length() > 70) base = base.substring(0, 70).replaceAll("-+$", "");
        if (explicit) {
            if (!SLUG.matcher(base).matches() || !slugify(source).equals(source.trim())) {
                throw new BusinessException("CRM_FORM_SLUG_INVALID", "Đường dẫn chỉ gồm chữ thường, số và dấu gạch ngang");
            }
            if (RESERVED_SLUGS.contains(base)) throw new BusinessException("CRM_FORM_SLUG_INVALID", "Đường dẫn này được hệ thống giữ");
            if (forms.existsBySlug(base)) throw new ConflictException("CRM_FORM_SLUG_TAKEN", "Đường dẫn đã có form khác dùng");
            return base;
        }
        String candidate = RESERVED_SLUGS.contains(base) ? base + "-form" : base;
        for (int i = 2; forms.existsBySlug(candidate); i++) candidate = base + "-" + i;
        return candidate;
    }

    static String slugify(String s) {
        String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT);
        return n.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    }

    private static String validRedirect(String raw) {
        String url = raw.trim();
        if (url.isEmpty()) return null;
        try {
            URI uri = URI.create(url);
            // Chỉ https: chặn javascript:, data: và http không mã hoá.
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || url.length() > 500) throw new IllegalArgumentException();
            return url;
        } catch (IllegalArgumentException bad) {
            throw new BusinessException("CRM_FORM_REDIRECT_INVALID", "Link chuyển trang phải là https hợp lệ, tối đa 500 ký tự");
        }
    }

    private static String requireTitle(String title) {
        String t = title == null ? "" : title.trim();
        if (t.isEmpty() || t.length() > 200) throw new BusinessException("CRM_FORM_TITLE_INVALID", "Tiêu đề form từ 1 đến 200 ký tự");
        return t;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    private FormView view(CrmForm f) {
        return new FormView(f.getId(), f.getSlug(), f.getKind(), f.getStatus(), f.getLocale(), f.getTitle(), f.getDescription(),
                CrmFormFields.parse(f.getFields()), f.getFieldsVersion(), f.getIdentityRule(), f.getDefaultCountry(), f.isInboxItem(),
                f.getSuccessMessage(), f.getSuccessRedirectUrl(), f.getClosesAt(), f.getMaxResponses(), f.isOnePerEmail(),
                f.isReceiptEnabled(), f.getReceiptSubject(), f.getReceiptBody(), f.getTags().stream().sorted().toList(),
                f.getNotifyUserIds().stream().sorted().toList(), submissions.countByFormId(f.getId()), f.getPublishedAt(),
                f.getUpdatedAt(), f.getVersion(), config.publicUrl(f.getSlug()), eventService.view(f), CrmFormTheme.of(f));
    }
}
