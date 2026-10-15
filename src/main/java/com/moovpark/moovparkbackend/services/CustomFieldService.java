package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.CustomFieldRequests.FieldRequest;
import com.moovpark.moovparkbackend.dto.response.CustomFieldResponses.FieldDto;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CustomFieldDef;
import com.moovpark.moovparkbackend.models.enums.CustomFieldType;
import com.moovpark.moovparkbackend.repositories.CustomFieldDefRepository;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Trường tuỳ biến của học bạ (docs/HOC_BA_DIEN_TU_PLAN.md §3.7e): trung tâm mẹ định nghĩa, giáo viên nhập giá trị trên phiếu kỳ.
 * Giá trị lưu thành bản đồ {mã → giá trị JSON} trong phiếu; service này kiểm và chuẩn hoá bản đồ đó.
 */
@Service
@RequiredArgsConstructor
public class CustomFieldService {

    public static final String SCOPE_REPORT = "REPORT";
    static final int MAX_TEXT = 500;
    static final int MAX_LONG_TEXT = 4000;
    static final int MAX_FIELDS = 30;

    private final CustomFieldDefRepository repository;
    private final StudentRepository studentRepository;
    private final AttendanceRepository attendanceRepository;
    private final HomeworkStatsService homeworkStats;

    public static final Set<String> AUTO_SOURCES = Set.of(
            "student.full_name", "student.date_of_birth",
            "attendance.present_pct", "attendance.present_count", "attendance.absent_count",
            "attendance.excused_count", "attendance.sessions_count", "homework.submitted_pct");

    @Transactional(readOnly = true)
    public List<FieldDto> list(Integer rootId, boolean includeInactive) {
        var rows = includeInactive
                ? repository.findByRootTenantIdAndScopeOrderBySortOrderAscIdAsc(rootId, SCOPE_REPORT)
                : repository.findByRootTenantIdAndScopeAndActiveTrueOrderBySortOrderAscIdAsc(rootId, SCOPE_REPORT);
        return rows.stream().map(CustomFieldService::dto).toList();
    }

    @Transactional
    public FieldDto create(Integer rootId, FieldRequest request) {
        if (repository.findByRootTenantIdAndScopeAndCode(rootId, SCOPE_REPORT, request.code()).isPresent()) {
            throw new BusinessException("FIELD_CODE_TAKEN", "A field with this code already exists.");
        }
        if (repository.findByRootTenantIdAndScopeOrderBySortOrderAscIdAsc(rootId, SCOPE_REPORT).size() >= MAX_FIELDS) {
            throw new BusinessException("FIELD_LIMIT", "A center can define at most " + MAX_FIELDS + " report fields.");
        }
        CustomFieldDef def = CustomFieldDef.builder().rootTenantId(rootId).code(request.code()).type(request.type()).build();
        apply(def, request);
        return dto(repository.save(def));
    }

    @Transactional
    public FieldDto update(Integer rootId, Integer id, FieldRequest request) {
        CustomFieldDef def = owned(rootId, id);
        if (!def.getCode().equals(request.code())) {
            throw new BusinessException("FIELD_CODE_IMMUTABLE", "The code of a field cannot change; values already saved use it.");
        }
        if (def.getType() != request.type()) {
            throw new BusinessException("FIELD_TYPE_IMMUTABLE", "The type of a field cannot change; create a new field instead.");
        }
        if (!Objects.equals(def.getSource(), cleanSource(request.source()))) {
            throw new BusinessException("FIELD_SOURCE_IMMUTABLE", "The automatic source cannot change; create a new field instead.");
        }
        apply(def, request);
        return dto(repository.save(def));
    }

    private void apply(CustomFieldDef def, FieldRequest request) {
        Map<String, String> label = cleanLabels(request.label());
        if (label.isEmpty()) throw new BusinessException("FIELD_LABEL_REQUIRED", "Give the field a label in at least one language.");
        List<CustomFieldDef.Option> options = new ArrayList<>();
        if (request.type() == CustomFieldType.SELECT) {
            Set<String> seen = new HashSet<>();
            for (CustomFieldDef.Option o : request.options() == null ? List.<CustomFieldDef.Option>of() : request.options()) {
                if (o.value() == null || o.value().isBlank() || o.value().length() > 60 || !seen.add(o.value())) {
                    throw new BusinessException("FIELD_OPTIONS_INVALID", "Options need unique, non-empty values of at most 60 characters.");
                }
                options.add(new CustomFieldDef.Option(o.value(), cleanLabels(o.label())));
            }
            if (options.isEmpty()) throw new BusinessException("FIELD_OPTIONS_INVALID", "A select field needs at least one option.");
        }
        def.setLabel(label);
        String source = cleanSource(request.source());
        validateSource(def.getType(), source);
        def.setSource(source);
        def.setRequired(request.required());
        def.setOptions(options);
        if (request.sortOrder() != null) def.setSortOrder(request.sortOrder());
        if (request.active() != null) def.setActive(request.active());
    }

    /**
     * Kiểm và chuẩn hoá giá trị nhập: chỉ nhận mã của trường đang bật, đúng kiểu; chuỗi rỗng / null = bỏ giá trị.
     * Không kiểm "bắt buộc" ở đây (lưu nháp được thiếu) — nộp phiếu gọi {@link #assertRequiredFilled}.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> normalize(Integer rootId, Map<String, Object> values) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (values == null || values.isEmpty()) return out;
        Map<String, CustomFieldDef> defs = activeByCode(rootId);
        for (var entry : values.entrySet()) {
            CustomFieldDef def = defs.get(entry.getKey());
            if (def == null) {
                throw new BusinessException("FIELD_UNKNOWN", "Unknown or inactive report field: " + entry.getKey());
            }
            Object value = coerce(def, entry.getValue());
            if (value != null) out.put(def.getCode(), value);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public void assertRequiredFilled(Integer rootId, Map<String, Object> values) {
        List<String> missing = new ArrayList<>();
        for (CustomFieldDef def : activeByCode(rootId).values()) {
            if (def.isRequired() && (values == null || !values.containsKey(def.getCode()))) missing.add(def.getCode());
        }
        if (!missing.isEmpty()) {
            throw new BusinessException("REPORT_FIELDS_MISSING", "Fill the required fields before submitting: " + String.join(", ", missing));
        }
    }

    /** Ghi đè trường tự động bằng dữ liệu chuẩn tại thời điểm lưu; giá trị đi vào revision như trường nhập tay. */
    @Transactional(readOnly = true)
    public void populateAutomatic(com.moovpark.moovparkbackend.models.PeriodReport report,
                                  com.moovpark.moovparkbackend.models.AcademicPeriod period) {
        List<CustomFieldDef> defs = repository.findByRootTenantIdAndScopeAndActiveTrueOrderBySortOrderAscIdAsc(
                report.getRootTenantId(), SCOPE_REPORT).stream().filter(d -> d.getSource() != null).toList();
        if (defs.isEmpty()) return;
        var student = studentRepository.findById(report.getStudentId()).orElse(null);
        long present = 0, absent = 0, excused = 0;
        if (defs.stream().anyMatch(d -> d.getSource().startsWith("attendance."))) {
            for (var row : attendanceRepository.aggregateByStudentAndClassInRange(report.getStudentId(), report.getClassId(),
                    period.getStartDate(), period.getEndDate())) {
                switch (row.getStatus()) {
                    case PRESENT, LATE -> present += row.getTotal();
                    case ABSENT -> absent += row.getTotal();
                    case LEAVE_APPROVED, LEAVE_REQUESTED -> excused += row.getTotal();
                }
            }
        }
        long sessions = present + absent + excused;
        java.math.BigDecimal homeworkPct = defs.stream().anyMatch(d -> "homework.submitted_pct".equals(d.getSource()))
                ? homeworkStats.submittedPct(report.getClassId(), report.getStudentId(), period.getStartDate(), period.getEndDate()) : null;
        Map<String, Object> values = report.getCustomFields() == null
                ? new LinkedHashMap<>() : new LinkedHashMap<>(report.getCustomFields());
        for (CustomFieldDef def : defs) {
            Object value = switch (def.getSource()) {
                case "student.full_name" -> student == null ? null : student.getFullName();
                case "student.date_of_birth" -> student == null || student.getDateOfBirth() == null ? null : student.getDateOfBirth().toString();
                case "attendance.present_count" -> sessions == 0 ? null : present;
                case "attendance.absent_count" -> sessions == 0 ? null : absent;
                case "attendance.excused_count" -> sessions == 0 ? null : excused;
                case "attendance.sessions_count" -> sessions == 0 ? null : sessions;
                case "attendance.present_pct" -> present + absent == 0 ? null
                        : java.math.BigDecimal.valueOf(present * 100).divide(java.math.BigDecimal.valueOf(present + absent), 2,
                        java.math.RoundingMode.HALF_UP);
                case "homework.submitted_pct" -> homeworkPct;
                default -> null;
            };
            if (value == null) values.remove(def.getCode()); else values.put(def.getCode(), value);
        }
        report.setCustomFields(values);
    }

    /** Các dòng "nhãn — giá trị" in trên PDF, theo thứ tự định nghĩa; chỉ trường có giá trị. Trường đã tắt vẫn in nếu phiếu đã có giá trị. */
    @Transactional(readOnly = true)
    public List<String[]> rows(Integer rootId, Map<String, Object> values, String lang) {
        List<String[]> out = new ArrayList<>();
        if (values == null || values.isEmpty()) return out;
        for (CustomFieldDef def : repository.findByRootTenantIdAndScopeOrderBySortOrderAscIdAsc(rootId, SCOPE_REPORT)) {
            Object value = values.get(def.getCode());
            if (value == null) continue;
            out.add(new String[]{pick(def.getLabel(), lang), display(def, value, lang)});
        }
        return out;
    }

    /** Giá trị kèm nhãn + kiểu, cho phụ huynh đọc bản đã phát hành mà không cần gọi định nghĩa (và vẫn đúng khi trường đã tắt). */
    @Transactional(readOnly = true)
    public List<com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.CustomFieldValue> describe(Integer rootId, Map<String, Object> values) {
        List<com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.CustomFieldValue> out = new ArrayList<>();
        if (values == null || values.isEmpty()) return out;
        for (CustomFieldDef def : repository.findByRootTenantIdAndScopeOrderBySortOrderAscIdAsc(rootId, SCOPE_REPORT)) {
            Object value = values.get(def.getCode());
            if (value == null) continue;
            Object shown = value;
            if (def.getType() == CustomFieldType.SELECT) {
                shown = def.getOptions().stream().filter(o -> o.value().equals(value.toString())).findFirst()
                        .map(o -> (Object) (o.label() == null || o.label().isEmpty() ? o.value() : o.label())).orElse(value);
            }
            out.add(new com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.CustomFieldValue(def.getCode(), def.getLabel(),
                    def.getType().name(), shown));
        }
        return out;
    }

    /** Định nghĩa của các trường có giá trị trong {@code values}, theo thứ tự trung tâm đặt — cho renderer layout. */
    @Transactional(readOnly = true)
    public List<CustomFieldDef> definitionsWithValues(Integer rootId, Map<String, Object> values) {
        if (values == null || values.isEmpty()) return List.of();
        return repository.findByRootTenantIdAndScopeOrderBySortOrderAscIdAsc(rootId, SCOPE_REPORT).stream()
                .filter(d -> values.get(d.getCode()) != null).toList();
    }

    public String displayValue(CustomFieldDef def, Object value, String lang) {
        return display(def, value, lang);
    }

    // ───────────────────────── nội bộ ─────────────────────────

    private Object coerce(CustomFieldDef def, Object raw) {
        if (raw == null || (raw instanceof String s && s.isBlank())) return null;
        switch (def.getType()) {
            case TEXT -> { return text(def, raw, MAX_TEXT); }
            case LONG_TEXT -> { return text(def, raw, MAX_LONG_TEXT); }
            case NUMBER -> {
                if (raw instanceof Number n) return n;
                try { return new java.math.BigDecimal(raw.toString().trim()); }
                catch (NumberFormatException ex) { throw invalid(def, "must be a number"); }
            }
            case DATE -> {
                try { return LocalDate.parse(raw.toString().trim()).toString(); }
                catch (DateTimeParseException ex) { throw invalid(def, "must be a date (yyyy-MM-dd)"); }
            }
            case BOOLEAN -> {
                if (raw instanceof Boolean b) return b;
                String s = raw.toString().trim().toLowerCase(Locale.ROOT);
                if (s.equals("true") || s.equals("false")) return Boolean.valueOf(s);
                throw invalid(def, "must be true or false");
            }
            case SELECT -> {
                String s = raw.toString();
                if (def.getOptions().stream().noneMatch(o -> o.value().equals(s))) throw invalid(def, "is not one of the options");
                return s;
            }
            default -> throw invalid(def, "has an unsupported type");
        }
    }

    private String text(CustomFieldDef def, Object raw, int max) {
        String s = raw.toString().strip();
        if (s.length() > max) throw invalid(def, "is longer than " + max + " characters");
        return s;
    }

    private static BusinessException invalid(CustomFieldDef def, String why) {
        return new BusinessException("FIELD_VALUE_INVALID", "Field '" + def.getCode() + "' " + why + ".");
    }

    private String display(CustomFieldDef def, Object value, String lang) {
        if (def.getType() == CustomFieldType.SELECT) {
            return def.getOptions().stream().filter(o -> o.value().equals(value.toString())).findFirst()
                    .map(o -> o.label() == null || o.label().isEmpty() ? o.value() : pick(o.label(), lang)).orElse(value.toString());
        }
        if (def.getType() == CustomFieldType.BOOLEAN) return Boolean.TRUE.equals(value) ? "✓" : "—";
        if (value instanceof java.math.BigDecimal bd) return bd.stripTrailingZeros().toPlainString();
        return value.toString();
    }

    private Map<String, CustomFieldDef> activeByCode(Integer rootId) {
        Map<String, CustomFieldDef> out = new LinkedHashMap<>();
        repository.findByRootTenantIdAndScopeAndActiveTrueOrderBySortOrderAscIdAsc(rootId, SCOPE_REPORT).forEach(d -> out.put(d.getCode(), d));
        return out;
    }

    private static Map<String, String> cleanLabels(Map<String, String> raw) {
        Map<String, String> out = new LinkedHashMap<>();
        if (raw == null) return out;
        raw.forEach((lang, text) -> {
            if (lang != null && text != null && !text.isBlank()) out.put(lang.strip().toLowerCase(Locale.ROOT), text.strip());
        });
        return out;
    }

    private static String cleanSource(String source) {
        return source == null || source.isBlank() ? null : source.strip();
    }

    private static void validateSource(CustomFieldType type, String source) {
        if (source == null) return;
        if (!AUTO_SOURCES.contains(source)) throw new BusinessException("FIELD_SOURCE_INVALID", "Unknown automatic source: " + source);
        CustomFieldType expected = source.equals("student.full_name") ? CustomFieldType.TEXT
                : source.equals("student.date_of_birth") ? CustomFieldType.DATE : CustomFieldType.NUMBER;
        if (type != expected) throw new BusinessException("FIELD_SOURCE_TYPE_INVALID", "Automatic source " + source + " requires type " + expected + ".");
    }

    static String pick(Map<String, String> labels, String lang) {
        if (labels == null || labels.isEmpty()) return "";
        if (lang != null && labels.get(lang) != null) return labels.get(lang);
        if (labels.get("en") != null) return labels.get("en");
        return labels.values().iterator().next();
    }

    private CustomFieldDef owned(Integer rootId, Integer id) {
        return repository.findById(id).filter(d -> rootId.equals(d.getRootTenantId()))
                .orElseThrow(() -> new ResourceNotFoundException("Field not found: " + id));
    }

    private static FieldDto dto(CustomFieldDef d) {
        return new FieldDto(d.getId(), d.getScope(), d.getCode(), d.getType(), d.getSource(), d.getLabel(), d.isRequired(), d.getOptions(),
                d.getSortOrder(), d.isActive());
    }
}
