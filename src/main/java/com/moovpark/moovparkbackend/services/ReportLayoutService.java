package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.assessment.LayoutDocument;
import com.moovpark.moovparkbackend.assessment.LayoutDocument.Block;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ReportLayout;
import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;
import com.moovpark.moovparkbackend.models.enums.ReportLayoutScope;
import com.moovpark.moovparkbackend.repositories.ReportLayoutRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Layout học bạ dạng khối của trung tâm mẹ (docs/HOC_BA_DIEN_TU_PLAN.md §3.7f): soạn nháp, kiểm cấu trúc, công bố bất biến, phiên
 * bản mới. Mỗi trung tâm có tối đa một layout đang PUBLISHED; phiếu kỳ in theo nó, chưa có thì in bằng bộ dựng cũ.
 */
@Service
@RequiredArgsConstructor
public class ReportLayoutService {

    static final Set<String> BLOCK_TYPES = Set.of("HEADER", "STUDENT_INFO", "GRADE_TABLE", "CLASSIFICATION", "COMMENT", "AI_HIGHLIGHTS",
            "CUSTOM_FIELDS", "SIGNATURES", "RICH_TEXT", "PAGE_BREAK", "FOOTER", "RADAR", "ATTENDANCE", "PROGRESS_CHART");
    static final int MAX_BLOCKS = 40;
    static final int MAX_TEXT = 4000;
    private static final Pattern COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");
    private static final Pattern LANG = Pattern.compile("^[a-z]{2,3}$");

    private final ReportLayoutRepository repository;
    private final CourseRepository courseRepository;
    private final AcademicProgramRepository programRepository;
    private final PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.ClassRepository classRepository;
    private final ObjectMapper mapper = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);

    @Transactional(readOnly = true)
    public List<ReportLayout> list(Integer rootId) {
        return repository.findByRootTenantIdOrderByLineageIdAscVersionDesc(rootId);
    }

    @Transactional(readOnly = true)
    public ReportLayout get(Integer rootId, Integer id) {
        return owned(rootId, id);
    }

    @Transactional
    public ReportLayout create(Integer rootId, Integer userId, String name, JsonNode layout) {
        return create(rootId, userId, name, layout, ReportLayoutScope.ROOT, rootId);
    }

    @Transactional
    public ReportLayout create(Integer rootId, Integer userId, String name, JsonNode layout, ReportLayoutScope requestedScope, Integer requestedScopeId) {
        LayoutDocument doc = parseAndValidate(layout);
        ReportLayoutScope scope = requestedScope == null ? ReportLayoutScope.ROOT : requestedScope;
        Integer scopeId = requestedScopeId == null && scope == ReportLayoutScope.ROOT ? rootId : requestedScopeId;
        validateScope(rootId, scope, scopeId);
        return repository.save(ReportLayout.builder().rootTenantId(rootId).scope(scope).scopeId(scopeId).lineageId(UUID.randomUUID()).name(cleanName(name))
                .layout(write(doc)).createdByUserId(userId).build());
    }

    @Transactional
    public ReportLayout update(Integer rootId, Integer id, String name, JsonNode layout) {
        ReportLayout row = owned(rootId, id);
        if (row.getStatus() != FrameworkStatus.DRAFT) {
            throw new BusinessException("LAYOUT_IMMUTABLE", "Published layouts cannot be edited. Create a new version.");
        }
        row.setName(cleanName(name));
        row.setLayout(write(parseAndValidate(layout)));
        return repository.save(row);
    }

    @Transactional
    public ReportLayout publish(Integer rootId, Integer userId, Integer id) {
        ReportLayout row = owned(rootId, id);
        if (row.getStatus() != FrameworkStatus.DRAFT) throw new BusinessException("LAYOUT_NOT_DRAFT", "Only a draft layout can be published.");
        parseAndValidate(tree(row));
        repository.findFirstByRootTenantIdAndScopeAndScopeIdAndStatus(rootId, row.getScope(), row.getScopeId(), FrameworkStatus.PUBLISHED).ifPresent(old -> {
            old.setStatus(FrameworkStatus.ARCHIVED);
            repository.saveAndFlush(old);
        });
        row.setStatus(FrameworkStatus.PUBLISHED);
        row.setPublishedAt(LocalDateTime.now());
        row.setPublishedByUserId(userId);
        return repository.save(row);
    }

    @Transactional
    public ReportLayout newVersion(Integer rootId, Integer userId, Integer id) {
        ReportLayout source = owned(rootId, id);
        int next = repository.findFirstByLineageIdOrderByVersionDesc(source.getLineageId()).map(ReportLayout::getVersion).orElse(0) + 1;
        return repository.save(ReportLayout.builder().rootTenantId(rootId).scope(source.getScope()).scopeId(source.getScopeId())
                .lineageId(source.getLineageId()).version(next)
                .name(source.getName()).layout(source.getLayout()).createdByUserId(userId).build());
    }

    /** Layout đang công bố của trung tâm; rỗng = in bằng bộ dựng cũ. */
    @Transactional(readOnly = true)
    public Optional<LayoutDocument> active(Integer rootId) {
        return active(rootId, null);
    }

    /** Khoá thắng chương trình, chương trình thắng layout gốc. */
    @Transactional(readOnly = true)
    public Optional<LayoutDocument> active(Integer rootId, Integer classId) {
        if (classId != null) {
            var clazz = classRepository.findById(classId).orElse(null);
            if (clazz != null && clazz.getCourseId() != null) {
                var course = courseRepository.findById(clazz.getCourseId()).orElse(null);
                if (course != null) {
                    var byCourse = published(rootId, ReportLayoutScope.COURSE, course.getId());
                    if (byCourse.isPresent()) return byCourse;
                    var byProgram = published(rootId, ReportLayoutScope.PROGRAM, course.getProgramId());
                    if (byProgram.isPresent()) return byProgram;
                }
            }
        }
        return published(rootId, ReportLayoutScope.ROOT, rootId);
    }

    /** JSON chính xác của layout đang áp dụng, dùng để đóng băng PDF tại lần duyệt cuối. */
    @Transactional(readOnly = true)
    public Optional<String> activeSnapshot(Integer rootId, Integer classId) {
        return active(rootId, classId).map(this::write);
    }

    /** Đọc layout đã đóng băng trong revision; không resolve lại layout đang công bố. */
    public LayoutDocument readSnapshot(String snapshot) {
        try {
            return mapper.readValue(snapshot, LayoutDocument.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessException("LAYOUT_CORRUPT", "The report card layout snapshot cannot be read: " + ex.getOriginalMessage());
        }
    }

    private Optional<LayoutDocument> published(Integer rootId, ReportLayoutScope scope, Integer scopeId) {
        return repository.findFirstByRootTenantIdAndScopeAndScopeIdAndStatus(rootId, scope, scopeId, FrameworkStatus.PUBLISHED).map(this::read);
    }

    private void validateScope(Integer rootId, ReportLayoutScope scope, Integer scopeId) {
        if (scopeId == null) throw invalid("scopeId is required");
        boolean valid = switch (scope) {
            case ROOT -> rootId.equals(scopeId);
            case PROGRAM -> programRepository.findById(scopeId).map(p -> rootId.equals(rootOf(p.getPartnerId()))).orElse(false);
            case COURSE -> courseRepository.findById(scopeId).map(c -> rootId.equals(rootOf(c.getPartnerId()))).orElse(false);
        };
        if (!valid) throw new BusinessException("LAYOUT_SCOPE_INVALID", "Layout scope is outside this center.");
    }
    private Integer rootOf(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(com.moovpark.moovparkbackend.models.Partner::resolveTenantRootId).orElse(partnerId);
    }

    public LayoutDocument read(ReportLayout row) {
        try {
            return mapper.readValue(row.getLayout(), LayoutDocument.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessException("LAYOUT_CORRUPT", "The stored layout cannot be read: " + ex.getOriginalMessage());
        }
    }

    /** Kiểm một tài liệu layout (dùng cho xem thử không cần lưu). */
    public LayoutDocument parseAndValidate(JsonNode layout) {
        if (layout == null || !layout.isObject()) throw new BusinessException("LAYOUT_INVALID", "A layout must be a JSON object.");
        LayoutDocument doc;
        try {
            doc = mapper.treeToValue(layout, LayoutDocument.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessException("LAYOUT_INVALID", "The layout has an unknown or mistyped field: " + ex.getOriginalMessage());
        }
        validate(doc);
        return doc;
    }

    /** Layout mặc định để bắt đầu: đủ các khối thường dùng, một ngôn ngữ, chữ ký giáo viên + phụ huynh. */
    public JsonNode defaultLayout() {
        LayoutDocument doc = new LayoutDocument(
                new LayoutDocument.Page("A4", "PORTRAIT", 15, "AUTO"),
                new LayoutDocument.Theme("#1d3a8a", null, 1.0),
                new LayoutDocument.LocaleConfig(null, null, "STACKED"),
                List.of(block("HEADER"), block("STUDENT_INFO"), block("GRADE_TABLE"), block("CLASSIFICATION"), block("AI_HIGHLIGHTS"),
                        block("COMMENT"), block("CUSTOM_FIELDS"),
                        new Block("SIGNATURES", Map.of("en", "Communication with the family", "vi", "Trao đổi với gia đình"), null, List.of(
                                new LayoutDocument.Signer(Map.of("en", "Teacher", "vi", "Giáo viên"), null, null, "TEACHER"),
                                new LayoutDocument.Signer(Map.of("en", "Academic / Director", "vi", "Học vụ / Giám đốc"), null, null, "APPROVER"),
                                new LayoutDocument.Signer(Map.of("en", "Parent", "vi", "Phụ huynh"), null, null, "NONE")), null)));
        return mapper.valueToTree(doc);
    }

    /** Dữ liệu mẫu để xem thử layout mà chưa có phiếu thật. */
    public ReportLayoutData sampleData(String centerName, String lang) {
        Map<String, String> speaking = Map.of("en", "Speaking", "vi", "Nói");
        Map<String, String> listening = Map.of("en", "Listening", "vi", "Nghe");
        return new ReportLayoutData(centerName, "Nguyen Van A", "Starters 1", "English", "Ms. Lan", Map.of("en", "Term 1", "vi", "Học kỳ 1"),
                "Starters", "Participates actively and improves steadily.",
                List.of(new ReportLayoutData.Row(0, listening, "8.5 · Good", null, "#a8d5a2", false),
                        new ReportLayoutData.Row(1, Map.of("en", "Understands short spoken texts", "vi", "Hiểu đoạn hội thoại ngắn"), "Good", null, "#a8d5a2", false),
                        new ReportLayoutData.Row(0, speaking, "9 · Excellent", null, "#9fd3f5", false),
                        new ReportLayoutData.Row(1, Map.of("en", "Takes part in short dialogues", "vi", "Tham gia hội thoại ngắn"), "Excellent", null, "#9fd3f5", false)),
                List.of(new ReportLayoutData.Row(0, Map.of("en", "Result", "vi", "Xếp loại"), "Excellent")),
                List.of(new ReportLayoutData.Row(0, Map.of("en", "Homeroom teacher", "vi", "Giáo viên chủ nhiệm"), "Ms. Lan")),
                List.of("Confident in class"), List.of("Practise writing"), List.of("Move to Starters 2"), LocalDate.now(),
                List.of(new ReportLayoutData.Axis(listening, 0.85, 0.7, 0.75), new ReportLayoutData.Axis(speaking, 0.9, 0.8, 0.7),
                        new ReportLayoutData.Axis(Map.of("en", "Reading", "vi", "Đọc"), 0.75, 0.7, 0.8),
                        new ReportLayoutData.Axis(Map.of("en", "Writing", "vi", "Viết"), 0.6, 0.5, 0.65)),
                List.of(new ReportLayoutData.ProgressPoint(Map.of("en", "Term 1", "vi", "Học kỳ 1"), 0.62),
                        new ReportLayoutData.ProgressPoint(Map.of("en", "Term 2", "vi", "Học kỳ 2"), 0.78)),
                new ReportLayoutData.Attendance(18, 1, 1), 24, 3, "PLACEMENT", List.of(), null, null, null,
                LocalDate.of(2014, 6, 7),
                List.of(new ReportLayoutData.Legend(Map.of("en", "Level", "vi", "Mức đạt"), List.of(
                        new ReportLayoutData.LegendLevel("A", Map.of("en", "Excellent", "vi", "Xuất sắc"), "#9fd3f5", "90 → 100"),
                        new ReportLayoutData.LegendLevel("B", Map.of("en", "Good", "vi", "Tốt"), "#a8d5a2", "70 → 90"),
                        new ReportLayoutData.LegendLevel("C", Map.of("en", "Partially achieved", "vi", "Đạt một phần"), "#fbc66b", "40 → 70"),
                        new ReportLayoutData.LegendLevel("D", Map.of("en", "Not achieved", "vi", "Chưa đạt"), "#f2a0a0", "0 → 40")))));
    }

    // ───────────────────────── kiểm tra ─────────────────────────

    private void validate(LayoutDocument doc) {
        LayoutDocument.Page p = doc.page();
        if (!List.of("A4", "LETTER").contains(p.sizeOrDefault())) throw invalid("page.size must be A4 or LETTER");
        if (!List.of("PORTRAIT", "LANDSCAPE").contains(p.orientationOrDefault())) throw invalid("page.orientation must be PORTRAIT or LANDSCAPE");
        if (p.marginOrDefault() < 5 || p.marginOrDefault() > 40) throw invalid("page.marginMm must be between 5 and 40");
        if (!List.of("AUTO", "LTR", "RTL").contains(p.directionOrDefault())) throw invalid("page.direction must be AUTO, LTR or RTL");
        if (doc.theme().primaryColor() != null && !COLOR.matcher(doc.theme().primaryColor()).matches()) {
            throw invalid("theme.primaryColor must look like #1d3a8a");
        }
        if (doc.theme().scaleOrDefault() < 0.7 || doc.theme().scaleOrDefault() > 1.4) throw invalid("theme.fontScale must be between 0.7 and 1.4");
        LayoutDocument.LocaleConfig l = doc.locale();
        for (String code : new String[]{l.primary(), l.secondary()}) {
            if (code != null && !LANG.matcher(code).matches()) throw invalid("locale codes must be 2-3 lowercase letters, e.g. vi, en, ar");
        }
        if (!List.of("STACKED", "INLINE").contains(l.modeOrDefault())) throw invalid("locale.mode must be STACKED or INLINE");
        if (doc.blocks().isEmpty()) throw invalid("Add at least one block");
        if (doc.blocks().size() > MAX_BLOCKS) throw invalid("At most " + MAX_BLOCKS + " blocks");
        for (Block b : doc.blocks()) {
            if (b.type() == null || !BLOCK_TYPES.contains(b.type())) throw invalid("Unknown block type: " + b.type());
            checkLabels(b.title(), "title");
            checkLabels(b.text(), "text");
            if (b.signers().size() > 4) throw invalid("A signatures block holds at most 4 signers");
            for (LayoutDocument.Signer s : b.signers()) {
                checkLabels(s.title(), "signer title");
                if (s.role() != null && !List.of("TEACHER", "APPROVER", "NONE").contains(s.role())) {
                    throw invalid("Signer role must be TEACHER, APPROVER or NONE");
                }
                // Ảnh chữ ký là tệp đã tải lên: đường dẫn tương đối của kho tệp, hoặc https (kho ảnh trên mây). Không nhận file:, http:, data:
                // hay đường dẫn đi ngược thư mục — renderer không được dùng để đọc tệp máy chủ.
                String image = s.imageUrl();
                if (image != null && (image.isBlank() || image.contains("..") || image.contains(":") && !image.startsWith("https://"))) {
                    throw invalid("A signature image must be a file uploaded to the center");
                }
            }
            for (String c : b.columns()) {
                if (!List.of("score", "level", "classAverage").contains(c)) throw invalid("GRADE_TABLE columns must be score, level or classAverage");
            }
        }
    }

    private void checkLabels(Map<String, String> labels, String what) {
        if (labels == null) return;
        for (var e : labels.entrySet()) {
            if (!LANG.matcher(e.getKey()).matches()) throw invalid(what + " language codes must be 2-3 lowercase letters");
            if (e.getValue() != null && e.getValue().length() > MAX_TEXT) throw invalid(what + " is longer than " + MAX_TEXT + " characters");
        }
    }

    private static BusinessException invalid(String message) {
        return new BusinessException("LAYOUT_INVALID", message);
    }

    private static Block block(String type) {
        return new Block(type, null, null, null, null);
    }

    private String write(LayoutDocument doc) {
        try {
            return mapper.writeValueAsString(doc);
        } catch (JsonProcessingException ex) {
            throw new BusinessException("LAYOUT_INVALID", "The layout cannot be saved: " + ex.getOriginalMessage());
        }
    }

    private JsonNode tree(ReportLayout row) {
        try {
            return mapper.readTree(row.getLayout());
        } catch (JsonProcessingException ex) {
            throw new BusinessException("LAYOUT_CORRUPT", ex.getOriginalMessage());
        }
    }

    private static String cleanName(String name) {
        String n = name == null ? "" : name.strip();
        if (n.isEmpty() || n.length() > 120) throw invalid("Give the layout a name of at most 120 characters");
        return n;
    }

    private ReportLayout owned(Integer rootId, Integer id) {
        return repository.findById(id).filter(l -> rootId.equals(l.getRootTenantId()))
                .orElseThrow(() -> new ResourceNotFoundException("Layout not found: " + id));
    }
}
