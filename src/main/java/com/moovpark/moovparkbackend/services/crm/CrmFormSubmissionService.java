package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmForm;
import com.moovpark.moovparkbackend.models.CrmFormSubmission;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmEmailKind;
import com.moovpark.moovparkbackend.models.enums.CrmFormIdentityRule;
import com.moovpark.moovparkbackend.models.enums.CrmFormKind;
import com.moovpark.moovparkbackend.models.enums.CrmFormStatus;
import com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmFormRepository;
import com.moovpark.moovparkbackend.repositories.CrmFormSubmissionRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertCommand;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertOutcome;
import com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Nhận một lượt điền form CRM công khai và đưa vào CRM (Phase F): tìm hoặc tạo khách, ghi câu trả lời, chia vùng, báo người
 * phụ trách, gửi thư xác nhận đồng ý và thư biên nhận nếu form bật.
 *
 * <p>WHY ghi thêm một {@link CrmMessage} đến mang {@code FORM_SENDER}: điểm khách (+10 mỗi lượt form) và dòng trên timeline đã
 * sẵn chạy theo loại thư này (như form liên hệ), nên form mới có điểm và timeline mà không thêm loại sự kiện nào.</p>
 *
 * <p>WHY trả "thành công giả" khi email thuộc khách đã xoá theo GDPR hoặc đã điền (form một-lần-mỗi-email): người ngoài
 * không được dò xem một địa chỉ có trong hệ thống hay không qua phản hồi khác nhau.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmFormSubmissionService {

    static final String SOURCE_NOTE_PREFIX = "Form: ";
    /** Tag gắn cho khách tạo từ SĐT trùng nhiều hồ sơ: sales gộp tay. */
    public static final String PHONE_AMBIGUOUS_TAG = "form-nghi-trung";
    private static final int SUBJECT_MAX = 255;
    private static final int BODY_MAX = 5000;
    private static final int UTM_MAX = 100;
    private static final Set<String> UTM_KEYS = Set.of("utm_source", "utm_medium", "utm_campaign", "utm_content", "utm_term");
    private static final Duration RECEIPT_COOLDOWN = Duration.ofHours(24);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final CrmFormRepository forms;
    private final CrmFormSubmissionRepository submissions;
    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmScoreService scoreService;
    private final CrmRoutingService routingService;
    private final CrmNotificationService notificationService;
    private final CrmManagers managers;
    private final UserRepository userRepository;
    private final CrmInquiryService inquiryService;
    private final CrmMarkets markets;
    private final CrmFormConfig config;
    private final EmailService emailService;
    private final PublicIntakeDeduplicationService deduplication;
    private final CrmFormEventService eventService;
    private final CrmFormMailer mailer;

    /** Dữ liệu người điền gửi lên. */
    public record Submit(Map<String, Object> answers, String idempotencyKey, Map<String, String> utm, String referrer) {
    }

    /** Điều người điền thấy sau khi gửi: lời cảm ơn và (tuỳ chọn) link chuyển trang. */
    public record Result(String successMessage, String redirectUrl, String ticketToken, String ticketStatus) {
        /** Dạng không có vé: form thường, ô bẫy, gửi trùng. */
        public Result(String successMessage, String redirectUrl) {
            this(successMessage, redirectUrl, null, null);
        }
    }

    /** Thông tin sự kiện cho người ngoài: không có link online (chỉ lộ trên vé và trong thư của người đã có chỗ). */
    public record PublicEvent(java.time.OffsetDateTime startsAt, java.time.OffsetDateTime endsAt, String timezone, String location,
                              String seatState, Long seatsLeft) {
    }

    /** Định nghĩa form công khai: bỏ đích map và mọi thứ nội bộ. */
    public record PublicField(String key, CrmFormFields.Type type, String label, String help, boolean required,
                              List<CrmFormFields.Option> options) {
    }

    public record PublicForm(String slug, String kind, String locale, String title, String description,
                             List<PublicField> fields, String state, String identityRule, PublicEvent event,
                             CrmFormTheme.Theme theme) {
        public PublicForm(String slug, String kind, String locale, String title, String description,
                          List<PublicField> fields, String state, String identityRule) {
            this(slug, kind, locale, title, description, fields, state, identityRule, null, null);
        }
    }

    @Transactional(readOnly = true)
    public PublicForm publicForm(String slug) {
        requireEnabled();
        CrmForm form = visible(slug);
        List<PublicField> fields = CrmFormFields.parse(form.getFields()).stream()
                .map(f -> new PublicField(f.key(), f.type(), f.label(), f.help(), f.required(), f.options())).toList();
        PublicEvent event = null;
        if (form.getKind() == CrmFormKind.EVENT) {
            requireEventsEnabled();
            event = new PublicEvent(form.getEventStartsAt(), form.getEventEndsAt(), form.getEventTimezone(), form.getEventLocation(),
                    eventService.seatState(form), eventService.seatsLeft(form));
        }
        return new PublicForm(form.getSlug(), form.getKind().name(), form.getLocale(), form.getTitle(), form.getDescription(),
                fields, isOpen(form) ? "OPEN" : "CLOSED", form.getIdentityRule().name(), event, CrmFormTheme.of(form));
    }

    @Transactional
    public Result submit(String slug, Submit in) {
        requireEnabled();
        CrmForm form = visible(slug);
        boolean event = form.getKind() == CrmFormKind.EVENT;
        if (event) requireEventsEnabled();
        // Khoá dòng form suốt giao dịch: các lượt đăng ký của MỘT sự kiện xếp hàng, nên số chỗ không bao giờ bị bán lố.
        // Form thường có trần lượt cũng phải xếp hàng, nếu không nhiều người cùng đọc "99 < 100" rồi cùng chèn và vượt trần.
        if (event || form.getMaxResponses() != null) form = eventService.lock(form.getId());
        if (!isOpen(form)) throw closed();
        // Đọc sẵn các tập lười: các UPDATE có clearAutomatically (điểm khách...) tách form khỏi phiên, đọc sau sẽ lỗi.
        Set<String> formTags = Set.copyOf(form.getTags());
        Set<Integer> notifyUserIds = Set.copyOf(form.getNotifyUserIds());
        Optional<CrmFormSubmission> replay = submissions.findByFormIdAndIdempotencyKey(form.getId(), in.idempotencyKey());
        if (replay.isPresent()) return result(form, replay.get());

        boolean emailRequired = form.getIdentityRule() == CrmFormIdentityRule.EMAIL_REQUIRED;
        CrmFormFields.Validated v = CrmFormFields.validateAnswers(CrmFormFields.parse(form.getFields()), in.answers(), emailRequired);

        // Hết chỗ mà không có danh sách chờ: từ chối trước khi tạo khách, để sự kiện đầy không đẻ ra khách rác.
        if (event) eventService.requireSeatOrWaitlist(form);

        String country = CrmCountries.normalizeOrDefault(v.mapped().get(CrmFormFields.Target.COUNTRY),
                form.getDefaultCountry() != null ? form.getDefaultCountry() : markets.defaultCountry());
        String email = v.mapped().get(CrmFormFields.Target.EMAIL);
        String phone = v.mapped().get(CrmFormFields.Target.PHONE);

        Resolved resolved = resolveContact(form, v, email, phone, country);
        if (resolved == null) return result(form); // email hoặc SĐT thuộc khách đã xoá theo GDPR: thành công giả
        CrmContact contact = resolved.contact();
        if (event) {
            // Đã có vé còn hiệu lực: KHÔNG trả token (ai biết email người khác cũng gửi được form), chỉ gửi lại vé tới đúng email đó.
            Optional<CrmFormSubmission> existing = eventService.activeTicket(form.getId(), contact.getId());
            if (existing.isPresent()) {
                CrmFormTicketStatus st = existing.get().getStatus();
                // WHY hạn mức theo vé: form công khai không cần đăng nhập, đổi tên mỗi lần gửi là qua mặt chống trùng nội dung
                // và có thể dội thư vé vào hộp thư của người khác. Vượt hạn mức thì vẫn trả thành công, chỉ không gửi thêm thư.
                if (eventService.claimPublicResend(existing.get().getId())) {
                    mailer.send(st == CrmFormTicketStatus.WAITLISTED ? CrmFormMailer.Kind.WAITLISTED : CrmFormMailer.Kind.REGISTERED,
                            eventService.snapshot(form, existing.get(), contact));
                }
                return new Result(form.getSuccessMessage(), form.getSuccessRedirectUrl(), null, "ALREADY_REGISTERED");
            }
        } else if (form.isOnePerEmail() && !resolved.created() && submissions.existsForContact(form.getId(), contact.getId())) {
            return result(form);
        }

        // Nguồn, tag của form và tag riêng của form (lọc "ai đã điền form này").
        if (contact.getSourceNote() == null || contact.getSourceNote().isBlank()) {
            contact.setSourceNote(cut(SOURCE_NOTE_PREFIX + form.getTitle(), 255));
        }
        contact.getTags().addAll(formTags);
        contact.getTags().add(cut("form-" + form.getSlug(), 60));
        if (resolved.ambiguousPhone()) contact.getTags().add(PHONE_AMBIGUOUS_TAG);
        LocalDateTime now = LocalDateTime.now();
        contact.setLastActivityAt(now);
        contact = contactRepository.save(contact);

        var subBuilder = CrmFormSubmission.builder().formId(form.getId()).contactId(contact.getId())
                .idempotencyKey(in.idempotencyKey()).fieldsVersion(form.getFieldsVersion())
                .answers(CrmFormFields.answersJson(v.answers())).consentChecked(v.consent())
                .utm(utmJson(in.utm())).referrer(cleanReferrer(in.referrer())).submittedAt(now);
        if (event) eventService.issue(form, subBuilder);
        CrmFormSubmission sub = submissions.save(subBuilder.build());
        // Thư vé đầu tiên đi ngay sau đây: bắt đầu hạn mức gửi lại từ lúc phát vé, nếu không lần điền lại đầu tiên vẫn gửi thêm một thư.
        if (event) eventService.claimPublicResend(sub.getId());

        CrmMessage message = messageRepository.save(CrmMessage.builder().contactId(contact.getId())
                .direction(CrmMessageDirection.IN).status(CrmMessageStatus.RECEIVED).fromAddress(CrmScoreService.FORM_SENDER)
                .subject(cut("Form: " + form.getTitle(), SUBJECT_MAX)).textBody(cut(readable(v.answers()), BODY_MAX)).sentAt(now)
                // Form đông người (sự kiện): vào hồ sơ và điểm nhưng không ngập Hộp thư của sales.
                .readAt(form.isInboxItem() ? null : now).doneAt(form.isInboxItem() ? null : now).build());
        sub.setMessageId(message.getId());
        submissions.save(sub);
        scoreService.recompute(contact.getId());
        // WHY đọc lại khách: recompute dùng UPDATE có clearAutomatically nên `contact` đã bị tách khỏi phiên với điểm và vòng đời cũ.
        // Chia vùng lưu lại thực thể đó sẽ ghi đè điểm vừa tính (mất cả +10 điểm form lẫn việc lên MQL).
        contact = contactRepository.findById(contact.getId()).orElse(contact);

        boolean routedNow = contact.getOwnerUserId() == null && routingService.routeNew(contact);
        notifyStaff(form, notifyUserIds, contact, sub, resolved.created(), routedNow);

        if (v.consent() && CrmMessageService.hasDeliverableEmail(contact)) {
            inquiryService.requestOptInConfirmation(contact, "crm-form:" + form.getId());
        }
        if (event) {
            // Thư vé (kèm .ics) thay cho thư biên nhận thường.
            mailer.send(sub.getStatus() == CrmFormTicketStatus.REGISTERED ? CrmFormMailer.Kind.REGISTERED : CrmFormMailer.Kind.WAITLISTED,
                    eventService.snapshot(form, sub, contact));
        } else if (form.isReceiptEnabled() && CrmMessageService.hasDeliverableEmail(contact)) {
            sendReceipt(form, contact);
        }
        return result(form, sub);
    }

    // ───────────────────────── tìm hoặc tạo khách ─────────────────────────

    private record Resolved(CrmContact contact, boolean created, boolean ambiguousPhone) {
    }

    private Resolved resolveContact(CrmForm form, CrmFormFields.Validated v, String email, String phone, String country) {
        String name = v.mapped().get(CrmFormFields.Target.CONTACT_NAME);
        String center = v.mapped().get(CrmFormFields.Target.CENTER_NAME);
        String province = v.mapped().get(CrmFormFields.Target.PROVINCE);
        String note = "Tự điền form \"" + cut(form.getTitle(), 100) + "\" — chỉ cung cấp thông tin, chưa đồng ý nhận bản tin";

        if (email != null) {
            // Kiểm trước thay vì bắt lỗi của upsert: ném lỗi trong upsert (@Transactional lồng) đánh dấu cả giao dịch ngoài là
            // chỉ-được-lùi, nên bắt lại rồi trả thành công giả vẫn làm commit thất bại.
            Optional<CrmContact> known = contactRepository.findByEmail(email);
            if (known.isPresent() && known.get().getErasedAt() != null) return null;
            UpsertOutcome out = contactService.upsert(new UpsertCommand(email, center, name, phone, province, country,
                    CrmSource.FORM, form.getId(), null, note));
            return new Resolved(out.contact(), out.created(), false);
        }
        // Chỉ có SĐT: gộp vào khách đã có SĐT đó (đúng một hồ sơ), không thì tạo khách email giữ chỗ như lead Meta.
        String hash = CrmContactService.phoneHash(phone, country);
        List<CrmContact> all = hash == null ? List.of() : contactRepository.findByPhoneHash(hash);
        List<CrmContact> live = all.stream().filter(c -> c.getErasedAt() == null).toList();
        if (live.isEmpty() && !all.isEmpty()) return null;
        if (live.size() == 1) {
            CrmContact existing = live.get(0);
            if (existing.getEmailKind() != CrmEmailKind.PLACEHOLDER) {
                // Hồ sơ có email thật: upsert theo email điền các chỗ trống mà không đổi nguồn hay đồng ý.
                UpsertOutcome out = contactService.upsert(new UpsertCommand(existing.getEmail(), center, name, phone, province,
                        country, CrmSource.FORM, form.getId(), null, note));
                return new Resolved(out.contact(), false, false);
            }
            return new Resolved(fillBlanks(existing, center, name, province), false, false);
        }
        String placeholder = "form-" + form.getId() + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "@form.invalid";
        UpsertOutcome out = contactService.upsert(new UpsertCommand(placeholder, center, name, phone, province, country,
                CrmSource.FORM, form.getId(), null, note));
        CrmContact c = out.contact();
        c.setEmailKind(CrmEmailKind.PLACEHOLDER);
        return new Resolved(contactRepository.save(c), true, live.size() > 1);
    }

    private CrmContact fillBlanks(CrmContact c, String center, String name, String province) {
        if (c.getCenterName() == null || c.getCenterName().isBlank()) c.setCenterName(center);
        if (c.getContactName() == null || c.getContactName().isBlank()) c.setContactName(name);
        if (c.getProvince() == null || c.getProvince().isBlank()) c.setProvince(province);
        return contactRepository.save(c);
    }

    // ───────────────────────── thông báo, thư ─────────────────────────

    private void notifyStaff(CrmForm form, Set<Integer> notifyUserIds, CrmContact contact, CrmFormSubmission sub, boolean created,
                             boolean routedNow) {
        Map<String, Object> payload = Map.of("formId", form.getId(), "form", cut(form.getTitle(), 100),
                "country", String.valueOf(contact.getCountry()));
        String key = "form-sub:" + sub.getId();
        Set<Integer> recipients = new LinkedHashSet<>();
        if (contact.getOwnerUserId() == null) {
            // Chưa chia được cho ai: báo marketing và giám đốc nước (như lead Meta).
            Set<Integer> triage = new LinkedHashSet<>();
            userRepository.findByRole(UserRole.SYSTEM_MARKETING).stream().filter(User::isEnabled).forEach(u -> triage.add(u.getId()));
            triage.addAll(managers.of(contact.getCountry(), null));
            if (!triage.isEmpty()) {
                notificationService.notifyAll(triage, CrmNotificationService.LEAD_CREATED, contact.getId(),
                        Map.of("source", CrmSource.FORM.name(), "country", String.valueOf(contact.getCountry())), key + ":created");
            }
            recipients.addAll(notifyUserIds);
            recipients.removeAll(triage);
        } else {
            // Khách mới được chia: Phase L (hoặc gán trực tiếp) đã báo LEAD_ASSIGNED. Khách cũ điền thêm: báo người phụ trách.
            if (!created && !routedNow) recipients.add(contact.getOwnerUserId());
            recipients.addAll(notifyUserIds);
        }
        if (!recipients.isEmpty()) {
            notificationService.notifyAll(recipients, CrmNotificationService.FORM_SUBMITTED, contact.getId(), payload, key + ":submitted");
        }
    }

    /**
     * Thư biên nhận: chữ do marketing viết, chỉ thay {@code {{name}}}; KHÔNG chép lại câu trả lời tự do, nếu không form
     * thành máy gửi nội dung tuỳ ý tới email của người khác. Mỗi email mỗi form nhận tối đa một thư trong 24 giờ. Gửi sau
     * commit để thư không nói tới một lượt điền chưa lưu.
     */
    private void sendReceipt(CrmForm form, CrmContact contact) {
        String to = contact.getEmail();
        var claim = deduplication.claim("crm_form_receipt", RECEIPT_COOLDOWN, String.valueOf(form.getId()), to.toLowerCase(Locale.ROOT));
        if (!claim.accepted()) return;
        String name = contact.getContactName() == null ? "" : contact.getContactName();
        String body = form.getReceiptBody().replace("{{name}}", name);
        String subject = form.getReceiptSubject() != null ? form.getReceiptSubject() : form.getTitle();
        String html = EmailLayout.wrap(form.getTitle(), EmailLayout.p(EmailLayout.esc(body).replace("\n", "<br>")));
        Runnable send = () -> {
            try {
                emailService.sendEmail(to, subject, html);
            } catch (RuntimeException ex) {
                log.warn("[CRM-FORM] gửi thư biên nhận lỗi: {}", ex.getClass().getSimpleName());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }

    // ───────────────────────── nội bộ ─────────────────────────

    private void requireEnabled() {
        if (!config.enabled()) throw new ResourceNotFoundException("Form không tồn tại");
    }

    private void requireEventsEnabled() {
        if (!config.eventsEnabled()) throw new ResourceNotFoundException("Form không tồn tại");
    }

    /** Form người ngoài được thấy: đã xuất bản hoặc đã đóng. Bản nháp và đã lưu trữ coi như không tồn tại. */
    /** Kiểm slug có form công khai hay không (404 nếu không). Gọi TRƯỚC hạn mức và Turnstile để slug bịa không tốn hạn mức hay lượt xác minh. */
    @Transactional(readOnly = true)
    public void requirePublic(String slug) {
        requireEnabled();
        visible(slug);
    }

    /**
     * Kết quả người điền thấy khi lượt gửi bị chống trùng nuốt: vẫn phải là lời cảm ơn của form, không phải chữ mặc định.
     * Chống trùng chỉ bỏ qua việc ghi lượt mới, không đổi thứ người điền thấy so với lượt đầu.
     */
    @Transactional(readOnly = true)
    public Result publicResult(String slug) {
        requireEnabled();
        return result(visible(slug));
    }

    private CrmForm visible(String slug) {
        CrmForm form = forms.findBySlug(slug == null ? "" : slug).orElseThrow(() -> new ResourceNotFoundException("Form không tồn tại"));
        if (form.getStatus() == CrmFormStatus.DRAFT || form.getStatus() == CrmFormStatus.ARCHIVED) {
            throw new ResourceNotFoundException("Form không tồn tại");
        }
        return form;
    }

    private boolean isOpen(CrmForm form) {
        if (form.getStatus() != CrmFormStatus.PUBLISHED) return false;
        if (form.getClosesAt() != null && !LocalDateTime.now().isBefore(form.getClosesAt())) return false;
        if (form.getKind() == CrmFormKind.EVENT) return !eventService.ended(form);
        return form.getMaxResponses() == null || submissions.countByFormId(form.getId()) < form.getMaxResponses();
    }

    private static BusinessException closed() {
        return new BusinessException("CRM_FORM_CLOSED", "Form đã đóng nhận câu trả lời");
    }

    private static Result result(CrmForm form) {
        return new Result(form.getSuccessMessage(), form.getSuccessRedirectUrl());
    }

    private static Result result(CrmForm form, CrmFormSubmission sub) {
        if (sub.getTicketToken() == null) return result(form);
        return new Result(form.getSuccessMessage(), form.getSuccessRedirectUrl(), sub.getTicketToken(), sub.getStatus().name());
    }

    /** Chữ đọc được của các câu trả lời: mỗi dòng "Câu hỏi: trả lời". Hiện ở timeline và Hộp thư. */
    private static String readable(List<CrmFormFields.Answer> answers) {
        StringBuilder sb = new StringBuilder();
        for (CrmFormFields.Answer a : answers) {
            sb.append(a.label()).append(": ").append(a.text()).append('\n');
        }
        return sb.toString().trim();
    }

    private static String utmJson(Map<String, String> utm) {
        if (utm == null || utm.isEmpty()) return null;
        Map<String, String> clean = new LinkedHashMap<>();
        utm.forEach((k, v) -> {
            if (k != null && v != null && UTM_KEYS.contains(k.toLowerCase(Locale.ROOT)) && !v.isBlank()) {
                clean.put(k.toLowerCase(Locale.ROOT), cut(v.trim(), UTM_MAX));
            }
        });
        if (clean.isEmpty()) return null;
        try {
            return MAPPER.writeValueAsString(clean);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    /** Referrer bỏ query và fragment: token hay email người dùng có thể nằm ở đó. */
    private static String cleanReferrer(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return cut(CrmWebhookService.stripQueryAndFragment(raw), 500);
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
