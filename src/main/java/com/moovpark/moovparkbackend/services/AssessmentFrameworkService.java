package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkValidator;
import com.moovpark.moovparkbackend.assessment.FrameworkValidator.Issue;
import com.moovpark.moovparkbackend.dto.request.AssessmentFrameworkRequests.FrameworkRequest;
import com.moovpark.moovparkbackend.dto.request.AssessmentFrameworkRequests.PreviewEntry;
import com.moovpark.moovparkbackend.dto.request.AssessmentFrameworkRequests.PreviewRequest;
import com.moovpark.moovparkbackend.dto.response.AssessmentFrameworkResponses.FrameworkDetail;
import com.moovpark.moovparkbackend.dto.response.AssessmentFrameworkResponses.FrameworkExport;
import com.moovpark.moovparkbackend.dto.response.AssessmentFrameworkResponses.FrameworkSummary;
import com.moovpark.moovparkbackend.dto.response.AssessmentFrameworkResponses.ValidationResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AssessmentFramework;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;
import com.moovpark.moovparkbackend.repositories.AssessmentFrameworkRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Khung đánh giá tuỳ biến của trung tâm (docs/HOC_BA_DIEN_TU_PLAN.md H2): soạn, kiểm, công bố, tạo phiên bản mới, xem trước kết
 * quả tính, xuất / nhập. Mọi thao tác theo trung tâm mẹ lấy từ token; khung của trung tâm khác luôn trả 404.
 *
 * <p>Phiên bản đã công bố bất biến (luật 10): sửa = {@link #newVersion}. Công bố phiên bản mới đưa phiên bản công bố trước của
 * cùng khung sang {@code ARCHIVED} — phiếu đã tạo vẫn tham chiếu và tính theo phiên bản cũ.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AssessmentFrameworkService {

    /** BigDecimal chính xác cho số thập phân trong khung (0,4 không thành 0,40000000000000002). */
    private static final ObjectMapper MAPPER = new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    private static final String EMPTY_DEFINITION = "{\"scales\":[],\"mappings\":[],\"items\":[],\"classifications\":[]}";

    private final AssessmentFrameworkRepository frameworkRepository;
    private final CourseRepository courseRepository;
    private final PartnerRepository partnerRepository;
    private final SkillDimensionService skillDimensionService;
    private final AssessmentEngine engine = new AssessmentEngine();

    // ═════════════════════════ đọc ═════════════════════════

    @Transactional(readOnly = true)
    public List<FrameworkSummary> list(Integer rootTenantId) {
        return frameworkRepository.findByRootTenantIdOrderByUpdatedAtDescIdDesc(rootTenantId).stream()
                .map(AssessmentFrameworkService::summary).toList();
    }

    @Transactional(readOnly = true)
    public FrameworkDetail get(Integer rootTenantId, Integer id) {
        return detail(load(rootTenantId, id));
    }

    @Transactional(readOnly = true)
    public FrameworkExport export(Integer rootTenantId, Integer id) {
        AssessmentFramework f = load(rootTenantId, id);
        return new FrameworkExport(f.getName(), f.getVersion(), f.getPackKey(), tree(f.getDefinition()));
    }

    // ═════════════════════════ soạn ═════════════════════════

    /** Tạo khung mới (phiên bản 1, DRAFT). {@code definition} null = khung rỗng; có thì là nhập từ bản xuất. */
    @Transactional
    public FrameworkDetail create(Integer rootTenantId, Integer actorUserId, FrameworkRequest request) {
        assertCourseInTenant(request.courseId(), rootTenantId);
        String definition = request.definition() == null ? EMPTY_DEFINITION : serialize(request.definition());
        AssessmentFramework saved = frameworkRepository.save(AssessmentFramework.builder()
                .rootTenantId(rootTenantId)
                .lineageId(UUID.randomUUID())
                .version(1)
                .name(request.name().trim())
                .packKey(blankToNull(request.packKey()))
                .courseId(request.courseId())
                .definition(definition)
                .createdByUserId(actorUserId)
                .build());
        return detail(saved);
    }

    @Transactional
    public FrameworkDetail update(Integer rootTenantId, Integer id, FrameworkRequest request) {
        AssessmentFramework f = load(rootTenantId, id);
        assertDraft(f);
        assertCourseInTenant(request.courseId(), rootTenantId);
        f.setName(request.name().trim());
        f.setCourseId(request.courseId());
        if (request.packKey() != null) f.setPackKey(blankToNull(request.packKey()));
        if (request.definition() != null) f.setDefinition(serialize(request.definition()));
        return detail(frameworkRepository.save(f));
    }

    /** Xoá bản nháp chưa từng công bố (phiên bản 1 chưa có phiếu nào dùng). Bản đã công bố không xoá được. */
    @Transactional
    public void delete(Integer rootTenantId, Integer id) {
        AssessmentFramework f = load(rootTenantId, id);
        assertDraft(f);
        frameworkRepository.delete(f);
    }

    // ═════════════════════════ kiểm & công bố ═════════════════════════

    @Transactional(readOnly = true)
    public ValidationResult validate(Integer rootTenantId, Integer id) {
        List<Issue> issues = allIssues(parse(load(rootTenantId, id).getDefinition()));
        return new ValidationResult(issues.isEmpty(), issues);
    }

    /** Lỗi của khung thuần cộng lỗi cần dữ liệu hệ thống: khoá kỹ năng phải thuộc taxonomy chuẩn của nền tảng. */
    private List<Issue> allIssues(Definition definition) {
        List<Issue> issues = new java.util.ArrayList<>(FrameworkValidator.validate(definition));
        java.util.Set<String> canonical = skillDimensionService.getCanonicalKeys();
        skillKeyIssues(definition.items(), "items", canonical, issues);
        return issues;
    }

    private static void skillKeyIssues(List<com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Item> items, String path,
                                       java.util.Set<String> canonical, List<Issue> issues) {
        for (int i = 0; i < items.size(); i++) {
            var item = items.get(i);
            String itemPath = path + "[" + i + "]";
            if (item.skillKey() != null && !item.skillKey().isBlank()
                    && !canonical.contains(item.skillKey().strip().toLowerCase(java.util.Locale.ROOT))) {
                issues.add(new Issue(itemPath, "UNKNOWN_SKILL", "Item '" + item.code() + "' uses skill key '" + item.skillKey()
                        + "' which is not one of the platform's skills."));
            }
            skillKeyIssues(item.children(), itemPath + ".children", canonical, issues);
        }
    }

    /** Công bố: chỉ khi khung hợp lệ. Bản công bố trước của cùng khung chuyển sang ARCHIVED. */
    @Transactional
    public FrameworkDetail publish(Integer rootTenantId, Integer actorUserId, Integer id) {
        AssessmentFramework f = load(rootTenantId, id);
        assertDraft(f);
        List<Issue> issues = allIssues(parse(f.getDefinition()));
        if (!issues.isEmpty()) {
            String sample = String.join("; ", issues.stream().limit(3).map(i -> i.path() + ": " + i.message()).toList());
            throw new BusinessException("FRAMEWORK_INVALID",
                    "The framework has " + issues.size() + " problem(s) and cannot be published. " + sample);
        }
        for (AssessmentFramework older : frameworkRepository.findByLineageIdAndStatus(f.getLineageId(), FrameworkStatus.PUBLISHED)) {
            older.setStatus(FrameworkStatus.ARCHIVED);
            frameworkRepository.save(older);
        }
        f.setStatus(FrameworkStatus.PUBLISHED);
        f.setPublishedAt(LocalDateTime.now());
        f.setPublishedByUserId(actorUserId);
        log.info("Assessment framework published: id={}, lineage={}, version={}", f.getId(), f.getLineageId(), f.getVersion());
        return detail(frameworkRepository.save(f));
    }

    /** Phiên bản mới (DRAFT) sao từ một phiên bản bất kỳ của cùng khung. Mỗi khung chỉ có một bản nháp tại một thời điểm. */
    @Transactional
    public FrameworkDetail newVersion(Integer rootTenantId, Integer actorUserId, Integer id) {
        AssessmentFramework source = load(rootTenantId, id);
        boolean hasDraft = frameworkRepository.findByLineageIdOrderByVersionDesc(source.getLineageId()).stream()
                .anyMatch(AssessmentFramework::isDraft);
        if (hasDraft) throw new IllegalStateException("This framework already has a draft version; finish or delete it first.");
        AssessmentFramework copy = frameworkRepository.save(AssessmentFramework.builder()
                .rootTenantId(rootTenantId)
                .lineageId(source.getLineageId())
                .version(frameworkRepository.maxVersion(source.getLineageId()) + 1)
                .name(source.getName())
                .packKey(source.getPackKey())
                .courseId(source.getCourseId())
                .definition(source.getDefinition())
                .createdByUserId(actorUserId)
                .build());
        return detail(copy);
    }

    // ═════════════════════════ xem trước ═════════════════════════

    /**
     * Tính thử với điểm mẫu, không ghi gì. Chạy được cả khung nháp chưa hợp lệ hoàn toàn; lỗi cấu trúc (vòng tham chiếu, biểu
     * thức sai) trả 400 kèm lý do.
     */
    @Transactional(readOnly = true)
    public AssessmentEngine.Output preview(Integer rootTenantId, Integer id, PreviewRequest request) {
        Definition definition = parse(load(rootTenantId, id).getDefinition());
        List<AssessmentEngine.Entry> entries = request.entries() == null ? List.of() : request.entries().stream()
                .map(AssessmentFrameworkService::toEntry).toList();
        try {
            return engine.compute(definition, new AssessmentEngine.Input(entries, request.autoValues(), null));
        } catch (RuntimeException ex) {
            throw new BusinessException("FRAMEWORK_INVALID", "The framework cannot be calculated: " + ex.getMessage());
        }
    }

    // ═════════════════════════ dùng cho phiếu (H2b) ═════════════════════════

    /**
     * Khung đã công bố áp cho một khoá: khung gắn đúng khoá đó, nếu không có thì khung dùng chung (không gắn khoá). Nhiều khung
     * cùng khớp thì lấy khung mới công bố nhất. Dùng lúc kỳ sang GRADING để chốt khung cho từng lớp.
     */
    @Transactional(readOnly = true)
    public java.util.Optional<Integer> resolvePublishedFor(Integer rootTenantId, Integer courseId) {
        List<AssessmentFramework> published = frameworkRepository.findByRootTenantIdAndStatus(rootTenantId, FrameworkStatus.PUBLISHED);
        java.util.Comparator<AssessmentFramework> newest = java.util.Comparator.comparing(
                (AssessmentFramework f) -> f.getPublishedAt() == null ? LocalDateTime.MIN : f.getPublishedAt())
                .thenComparing(AssessmentFramework::getId);
        return published.stream()
                .filter(f -> courseId != null && courseId.equals(f.getCourseId()))
                .max(newest)
                .or(() -> published.stream().filter(f -> f.getCourseId() == null).max(newest))
                .map(AssessmentFramework::getId);
    }

    /** Dòng khung (các phiên bản của cùng một khung dùng chung) — để biết hai kỳ có cùng khung hay không. */
    @Transactional(readOnly = true)
    public java.util.UUID lineageOf(Integer rootTenantId, Integer frameworkId) {
        return load(rootTenantId, frameworkId).getLineageId();
    }

    /** Nội dung khung dạng JSON cho view phụ huynh / PDF (nhãn, thang, cây mục). */
    @Transactional(readOnly = true)
    public JsonNode definitionTree(Integer rootTenantId, Integer frameworkId) {
        return tree(load(rootTenantId, frameworkId).getDefinition());
    }

    /** Khung phải thuộc trung tâm, đã công bố hoặc đã lưu trữ (không phải nháp) mới gắn được vào kỳ / phiếu. */
    @Transactional(readOnly = true)
    public Definition usableDefinition(Integer rootTenantId, Integer frameworkId) {
        AssessmentFramework f = load(rootTenantId, frameworkId);
        if (f.isDraft()) throw new BusinessException("FRAMEWORK_NOT_PUBLISHED", "Publish the framework before using it.");
        return parse(f.getDefinition());
    }

    // ═════════════════════════ helpers ═════════════════════════

    private AssessmentFramework load(Integer rootTenantId, Integer id) {
        return frameworkRepository.findByIdAndRootTenantId(id, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment framework not found."));
    }

    private void assertDraft(AssessmentFramework f) {
        if (!f.isDraft()) {
            throw new IllegalStateException("A published framework cannot be changed. Create a new version instead.");
        }
    }

    private void assertCourseInTenant(Integer courseId, Integer rootTenantId) {
        if (courseId == null) return;
        boolean inTenant = courseRepository.findById(courseId)
                .map(c -> partnerRepository.findById(c.getPartnerId()).map(Partner::resolveTenantRootId)
                        .map(rootTenantId::equals).orElse(false))
                .orElse(false);
        if (!inTenant) throw new ResourceNotFoundException("Course not found.");
    }

    /** JSON → Definition; sai cấu trúc (kiểu dữ liệu, enum lạ) là 400. */
    private static Definition parse(String json) {
        try {
            return MAPPER.readValue(json, Definition.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessException("FRAMEWORK_MALFORMED", "The framework JSON could not be read: " + ex.getOriginalMessage());
        }
    }

    /** Kiểm định dạng ngay khi lưu để không giữ JSON hỏng; nội dung nghiệp vụ kiểm ở bước kiểm / công bố. */
    private static String serialize(JsonNode definition) {
        try {
            String text = MAPPER.writeValueAsString(definition);
            parse(text);
            return text;
        } catch (JsonProcessingException ex) {
            throw new BusinessException("FRAMEWORK_MALFORMED", "The framework JSON could not be written.");
        }
    }

    private static JsonNode tree(String json) {
        try {
            return MAPPER.readTree(json);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored framework is not valid JSON.", ex);
        }
    }

    private static AssessmentEngine.Entry toEntry(PreviewEntry e) {
        return new AssessmentEngine.Entry(e.item(), e.component(), e.seq() == null ? 1 : e.seq(), e.score(), e.level(), e.weight());
    }

    private static FrameworkSummary summary(AssessmentFramework f) {
        return new FrameworkSummary(f.getId(), f.getLineageId().toString(), f.getVersion(), f.getStatus(), f.getName(),
                f.getCourseId(), f.getPackKey(), f.getPublishedAt(), f.getUpdatedAt());
    }

    private static FrameworkDetail detail(AssessmentFramework f) {
        return new FrameworkDetail(f.getId(), f.getLineageId().toString(), f.getVersion(), f.getStatus(), f.getName(),
                f.getCourseId(), f.getPackKey(), f.getPublishedAt(), f.getUpdatedAt(), tree(f.getDefinition()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
