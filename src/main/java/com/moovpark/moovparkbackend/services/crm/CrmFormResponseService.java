package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmForm;
import com.moovpark.moovparkbackend.models.CrmFormSubmission;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmFormStatus;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmFormRepository;
import com.moovpark.moovparkbackend.repositories.CrmFormSubmissionRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Câu trả lời của form CRM: danh sách, tóm tắt theo câu hỏi, tải CSV (Phase F1c).
 *
 * <p><b>Ai thấy gì:</b> admin và marketing thấy MỌI câu trả lời (quyết định 08/12), kể cả khách ngoài vùng của marketing; mở
 * hồ sơ khách ngoài vùng vẫn bị chặn như mọi nơi khác trong CRM. Sales chỉ thấy câu trả lời của khách mà họ nhìn thấy theo
 * phạm vi dữ liệu ({@link CrmContactSpecs#visibleTo}); tóm tắt của sales cũng chỉ tính trên các dòng đó, vì câu trả lời tự do
 * của người khác lọt vào tóm tắt là một đường rò.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmFormResponseService {

    static final int PAGE_MAX = 100;
    private static final int BATCH = 500;
    /** Trần số dòng khi tính tóm tắt hoặc xuất CSV: một form vượt trần thì phải lọc bớt trước. */
    static final int ROW_CAP = 50_000;
    private static final int LATEST = 5;
    private static final int TOP_COUNTRIES = 20;
    private static final int DAYS = 30;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final CrmFormRepository forms;
    private final CrmFormSubmissionRepository submissions;
    private final CrmContactRepository contactRepository;
    private final CrmAccessGuard guard;
    private final CrmFormConfig config;
    private final CrmAuditService auditService;

    /** Form như sales thấy: chỉ nhận dạng và số câu trả lời của khách họ nhìn thấy; không có cài đặt hay nội dung thư. */
    public record FormBrief(Integer id, String slug, String title, String kind, CrmFormStatus status, long submissionCount) {
    }

    public record SubmissionView(Long id, LocalDateTime submittedAt, Integer contactId, String contactName, String centerName,
                                 boolean consentChecked, boolean erased, List<CrmFormFields.Answer> answers,
                                 String ticketStatus, String ticketCode, LocalDateTime checkedInAt) {
    }

    public record SubmissionPage(List<SubmissionView> items, long total, int page, int size) {
    }

    public record Count(String label, long count) {
    }

    public record FieldSummary(String key, String label, CrmFormFields.Type type, long answered, List<Count> counts,
                               BigDecimal min, BigDecimal max, BigDecimal average, List<String> latest) {
    }

    public record DayCount(LocalDate day, long count) {
    }

    public record Summary(long total, long consented, List<DayCount> perDay, List<FieldSummary> fields) {
    }

    // ───────────────────────── phạm vi ─────────────────────────

    /** null = thấy tất cả; không thì tập khách được thấy (đã gồm điều kiện "có điền form này"). */
    private Set<Integer> visibleContacts(Integer formId, User viewer) {
        if (CrmAccess.canViewTeam(viewer)) return null;
        Specification<CrmContact> submittedToForm = (root, q, cb) -> {
            var sq = q.subquery(Integer.class);
            var s = sq.from(CrmFormSubmission.class);
            sq.select(s.get("contactId")).where(cb.equal(s.get("formId"), formId), cb.equal(s.get("contactId"), root.get("id")));
            return cb.exists(sq);
        };
        return contactRepository.findAll(CrmContactSpecs.visibleTo(guard.scopeOf(viewer)).and(submittedToForm)).stream()
                .map(CrmContact::getId).collect(Collectors.toSet());
    }

    private CrmForm requireForm(Integer id) {
        if (!config.enabled()) throw new ResourceNotFoundException("Tính năng form chưa bật");
        return forms.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy form " + id));
    }

    /** Duyệt các dòng người xem được, theo lô, từ mới đến cũ; dừng ở {@link #ROW_CAP}. */
    private void forEachVisible(Integer formId, User viewer, Consumer<CrmFormSubmission> each) {
        Set<Integer> visible = visibleContacts(formId, viewer);
        if (visible != null && visible.isEmpty()) return;
        Sort order = Sort.by(Sort.Order.desc("submittedAt"), Sort.Order.desc("id"));
        int seen = 0;
        for (int page = 0; seen < ROW_CAP; page++) {
            Pageable p = PageRequest.of(page, BATCH, order);
            Page<CrmFormSubmission> slice = visible == null ? submissions.findByFormId(formId, p)
                    : submissions.findByFormIdAndContactIdIn(formId, visible, p);
            for (CrmFormSubmission s : slice) {
                each.accept(s);
                if (++seen >= ROW_CAP) return;
            }
            if (!slice.hasNext()) return;
        }
    }

    // ───────────────────────── danh sách ─────────────────────────

    /** Các form mà người xem có câu trả lời để xem (sales: chỉ khách của mình). Không gồm bản lưu trữ và bản nháp chưa ai điền. */
    @Transactional(readOnly = true)
    public List<FormBrief> answerableForms(User viewer) {
        if (!config.enabled()) throw new ResourceNotFoundException("Tính năng form chưa bật");
        List<FormBrief> out = new ArrayList<>();
        for (CrmForm f : forms.findByStatusNotOrderByUpdatedAtDesc(CrmFormStatus.ARCHIVED)) {
            Set<Integer> visible = visibleContacts(f.getId(), viewer);
            long count = visible == null ? submissions.countByFormId(f.getId())
                    : visible.isEmpty() ? 0 : submissions.countByFormIdAndContactIdIn(f.getId(), visible);
            if (visible == null || count > 0) out.add(new FormBrief(f.getId(), f.getSlug(), f.getTitle(), f.getKind().name(), f.getStatus(), count));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public SubmissionPage page(Integer formId, int page, int size, User viewer) {
        requireForm(formId);
        int safeSize = Math.max(1, Math.min(PAGE_MAX, size));
        Pageable p = PageRequest.of(Math.max(0, page), safeSize, Sort.by(Sort.Order.desc("submittedAt"), Sort.Order.desc("id")));
        Set<Integer> visible = visibleContacts(formId, viewer);
        Page<CrmFormSubmission> result = visible == null ? submissions.findByFormId(formId, p)
                : visible.isEmpty() ? Page.empty(p) : submissions.findByFormIdAndContactIdIn(formId, visible, p);
        Map<Integer, CrmContact> byId = contactRepository.findAllById(result.getContent().stream().map(CrmFormSubmission::getContactId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(CrmContact::getId, c -> c));
        List<SubmissionView> items = result.getContent().stream().map(s -> {
            CrmContact c = byId.get(s.getContactId());
            boolean erased = s.getErasedAt() != null;
            return new SubmissionView(s.getId(), s.getSubmittedAt(), s.getContactId(), c == null || erased ? null : c.getContactName(),
                    c == null || erased ? null : c.getCenterName(), s.isConsentChecked(), erased, erased ? List.of() : answers(s),
                    s.getStatus() == null ? null : s.getStatus().name(),
                    s.getStatus() == null || s.getStatus() == com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus.CANCELLED ? null : s.getTicketCode(),
                    s.getCheckedInAt());
        }).toList();
        return new SubmissionPage(items, result.getTotalElements(), result.getNumber(), result.getSize());
    }

    // ───────────────────────── tóm tắt ─────────────────────────

    @Transactional(readOnly = true)
    public Summary summary(Integer formId, User viewer) {
        CrmForm form = requireForm(formId);
        List<CrmFormFields.Field> fields = CrmFormFields.parse(form.getFields());
        Map<String, Map<String, Long>> counts = new LinkedHashMap<>();
        Map<String, List<BigDecimal>> numbers = new LinkedHashMap<>();
        Map<String, List<String>> latest = new LinkedHashMap<>();
        Map<String, Long> answered = new LinkedHashMap<>();
        Map<LocalDate, Long> perDay = new LinkedHashMap<>();
        long[] totals = new long[2];
        LocalDate since = LocalDate.now().minusDays(DAYS - 1L);

        forEachVisible(formId, viewer, s -> {
            totals[0]++;
            if (s.isConsentChecked()) totals[1]++;
            LocalDate day = s.getSubmittedAt().toLocalDate();
            if (!day.isBefore(since)) perDay.merge(day, 1L, Long::sum);
            if (s.getErasedAt() != null) return;
            for (CrmFormFields.Answer a : answers(s)) {
                CrmFormFields.Field def = fields.stream().filter(f -> f.key().equals(a.key())).findFirst().orElse(null);
                if (def == null) continue; // câu hỏi đã xoá khỏi form: câu trả lời cũ vẫn ở danh sách, không vào tóm tắt
                answered.merge(a.key(), 1L, Long::sum);
                switch (def.type()) {
                    case SINGLE_CHOICE, MULTI_CHOICE -> {
                        for (String id : ids(a.value())) {
                            String label = def.options().stream().filter(o -> o.id().equals(id)).map(CrmFormFields.Option::label).findFirst().orElse(id);
                            counts.computeIfAbsent(a.key(), k -> new LinkedHashMap<>()).merge(label, 1L, Long::sum);
                        }
                    }
                    case COUNTRY -> counts.computeIfAbsent(a.key(), k -> new LinkedHashMap<>()).merge(String.valueOf(a.value()), 1L, Long::sum);
                    case CONSENT -> counts.computeIfAbsent(a.key(), k -> new LinkedHashMap<>()).merge("Yes", 1L, Long::sum);
                    case NUMBER -> {
                        try {
                            numbers.computeIfAbsent(a.key(), k -> new ArrayList<>()).add(new BigDecimal(String.valueOf(a.value())));
                        } catch (NumberFormatException ignored) {
                            // Giá trị cũ không còn là số: bỏ qua, không làm hỏng tóm tắt.
                        }
                    }
                    case SHORT_TEXT, LONG_TEXT -> {
                        List<String> l = latest.computeIfAbsent(a.key(), k -> new ArrayList<>());
                        if (l.size() < LATEST) l.add(a.text().length() > 300 ? a.text().substring(0, 300) : a.text());
                    }
                    default -> {
                        // EMAIL, PHONE, DATE: chỉ đếm số người trả lời. Email và SĐT không liệt kê ở tóm tắt.
                    }
                }
            }
        });

        List<FieldSummary> out = new ArrayList<>();
        for (CrmFormFields.Field f : fields) {
            if (f.type() == CrmFormFields.Type.SECTION) continue;
            List<Count> c = counts.getOrDefault(f.key(), Map.of()).entrySet().stream()
                    .sorted((x, y) -> Long.compare(y.getValue(), x.getValue())).limit(TOP_COUNTRIES)
                    .map(e -> new Count(e.getKey(), e.getValue())).toList();
            List<BigDecimal> n = numbers.getOrDefault(f.key(), List.of());
            BigDecimal min = n.stream().min(BigDecimal::compareTo).orElse(null);
            BigDecimal max = n.stream().max(BigDecimal::compareTo).orElse(null);
            BigDecimal avg = n.isEmpty() ? null : n.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(n.size()), 2, RoundingMode.HALF_UP).stripTrailingZeros();
            out.add(new FieldSummary(f.key(), f.label(), f.type(), answered.getOrDefault(f.key(), 0L), c, min, max, avg,
                    latest.getOrDefault(f.key(), List.of())));
        }
        List<DayCount> days = new ArrayList<>();
        for (int i = 0; i < DAYS; i++) {
            LocalDate d = since.plusDays(i);
            days.add(new DayCount(d, perDay.getOrDefault(d, 0L)));
        }
        return new Summary(totals[0], totals[1], days, out);
    }

    // ───────────────────────── CSV ─────────────────────────

    /**
     * CSV các câu trả lời người xem được. Email và SĐT che trừ khi người xem được xuất đầy đủ (admin). Ô bắt đầu bằng
     * {@code = + - @} được chèn dấu nháy (CSV injection: câu trả lời do người ngoài gõ). Ghi nhật ký mỗi lần tải.
     */
    @Transactional
    public String csv(Integer formId, User viewer) {
        CrmForm form = requireForm(formId);
        boolean full = CrmAccess.canExport(viewer);
        List<CrmFormFields.Field> fields = CrmFormFields.parse(form.getFields());
        List<List<String>> rows = new ArrayList<>();
        forEachVisible(formId, viewer, s -> {
            Map<String, CrmFormFields.Answer> byKey = s.getErasedAt() != null ? Map.of()
                    : answers(s).stream().collect(Collectors.toMap(CrmFormFields.Answer::key, a -> a, (x, y) -> x));
            List<String> row = new ArrayList<>();
            row.add(s.getSubmittedAt().toString());
            row.add(String.valueOf(s.getContactId()));
            for (CrmFormFields.Field f : fields) {
                if (f.type() == CrmFormFields.Type.SECTION) continue;
                CrmFormFields.Answer a = byKey.get(f.key());
                row.add(a == null ? "" : cell(f.type(), a.text(), full));
            }
            row.add(s.isConsentChecked() ? "yes" : "no");
            rows.add(row);
        });

        StringBuilder sb = new StringBuilder("﻿");
        List<String> header = new ArrayList<>(List.of("submitted_at", "contact_id"));
        fields.stream().filter(f -> f.type() != CrmFormFields.Type.SECTION).forEach(f -> header.add(f.label()));
        header.add("consent_checked");
        sb.append(header.stream().map(CrmCampaignReportService::csvCell).collect(Collectors.joining(","))).append("\r\n");
        for (List<String> r : rows) sb.append(r.stream().map(CrmCampaignReportService::csvCell).collect(Collectors.joining(","))).append("\r\n");

        auditService.record(full ? CrmAuditService.CONTACTS_EXPORT : CrmAuditService.CONTACTS_EXPORT_MASKED, viewer.getId(), null, null,
                Map.of("formId", formId, "rows", rows.size()));
        return sb.toString();
    }

    private static String cell(CrmFormFields.Type type, String text, boolean full) {
        if (full) return text;
        return switch (type) {
            case EMAIL -> CrmContactService.maskEmail(text);
            case PHONE -> CrmContactService.maskPhone(text);
            default -> text;
        };
    }

    // ───────────────────────── nội bộ ─────────────────────────

    private static List<CrmFormFields.Answer> answers(CrmFormSubmission s) {
        try {
            return MAPPER.readValue(s.getAnswers(), new TypeReference<List<CrmFormFields.Answer>>() { });
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private static Collection<String> ids(Object value) {
        if (value instanceof Collection<?> c) return c.stream().map(String::valueOf).toList();
        return value == null ? List.of() : List.of(String.valueOf(value));
    }
}
