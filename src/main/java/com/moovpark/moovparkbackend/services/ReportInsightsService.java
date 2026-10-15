package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Output;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkRadar;
import com.moovpark.moovparkbackend.models.AcademicPeriod;
import com.moovpark.moovparkbackend.models.AssessmentFramework;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.PeriodReport;
import com.moovpark.moovparkbackend.models.ReportRevision;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassPeriod;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.repositories.AcademicPeriodRepository;
import com.moovpark.moovparkbackend.repositories.ClassPeriodRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.AssessmentFrameworkRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.PlacementTestRepository;
import com.moovpark.moovparkbackend.repositories.PeriodReportRepository;
import com.moovpark.moovparkbackend.repositories.ReportRevisionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Radar, trung bình lớp, xếp hạng và biểu đồ tiến bộ của phiếu kỳ đã phát hành (docs/HOC_BA_DIEN_TU_PLAN.md luật 11, §3.6).
 *
 * <p>Trung bình lớp và xếp hạng chỉ hiện khi policy cho phép ({@code reportSettings.privacy.showClassAverage / showRank}) VÀ lớp có
 * ít nhất {@code minClassSize} (mặc định 3) học viên đã được phát hành phiếu trong kỳ — để phụ huynh không suy ra điểm của một bạn
 * khác từ con số trung bình của hai người. Chỉ đọc bản chụp đã phát hành, không bao giờ nội dung đang sửa.</p>
 */
@Service
@RequiredArgsConstructor
public class ReportInsightsService {

    static final int DEFAULT_MIN_CLASS_SIZE = 3;

    private final PeriodReportRepository reportRepository;
    private final ReportRevisionRepository revisionRepository;
    private final AcademicPeriodRepository periodRepository;
    private final ClassRepository classRepository;
    private final AcademicPolicyService academicPolicies;
    private final AssessmentFrameworkService frameworkService;
    private final AssessmentFrameworkRepository frameworkRepository;
    private final PlacementTestRepository placementTestRepository;
    private final ClassPeriodRepository classPeriodRepository;
    private final StudentClassRepository studentClassRepository;
    private final TeacherRepository teacherRepository;
    private final PartnerRepository partnerRepository;

    /** Quyền riêng tư của một lớp, đã gộp gói quốc gia → trung tâm → chi nhánh → khoá. */
    public record Privacy(boolean showClassAverage, boolean showRank, int minClassSize) {}

    public record ProgressPoint(Map<String, String> period, Double value) {}

    /**
     * Phần "phân tích" của một phiếu đã phát hành. {@code classAverage} (điểm thô theo mã mục) và {@code rank} null khi bị ẩn;
     * {@code classSize} luôn null khi cả hai đều ẩn để không lộ sĩ số khi chưa được phép.
     */
    public record Insights(List<FrameworkRadar.Axis> radar, Map<String, BigDecimal> classAverage, Integer classSize, Integer rank,
                           List<ProgressPoint> progress, String acknowledgementMode, String previousKind) {
        public static Insights empty() {
            return new Insights(List.of(), null, null, null, List.of(), "OPTIONAL", null);
        }
    }

    /**
     * Một dòng so sánh. {@code averageOverall} là trung bình điểm chung 0–1 của các phiếu đã phát hành; {@code promotedPct} là tỉ lệ
     * học viên đạt mức xếp loại có cờ lên level (0–100, chỉ tính phiếu theo khung có dùng cờ này; null khi không có khung nào dùng).
     */
    public record CompareRow(String key, Integer refId, String label, int classes, int students, int released,
                             Double averageOverall, Double promotedPct) {}

    /** Kết quả khung của kỳ so sánh và nó là gì: PERIOD (phiếu kỳ trước đã phát hành) hay PLACEMENT (kiểm tra đầu vào). */
    public record Comparison(Output output, String kind) {}

    /**
     * Mốc đầu vào: kiểm tra đầu vào đã chấm theo khung CÙNG DÒNG KHUNG với phiếu, của lead đã thành đơn của học viên. Dùng làm
     * "kỳ trước" cho phiếu kỳ đầu tiên (khi chưa có phiếu đã phát hành nào trước đó) để phụ huynh thấy tiến bộ từ lúc vào.
     */
    @Transactional(readOnly = true)
    public Comparison placementBaseline(PeriodReport report, Integer frameworkId, Batch batch) {
        if (frameworkId == null) return null;
        for (var test : placementTestRepository.findScoredForStudent(report.getStudentId())) {
            if (test.getResultCalc() == null || !report.getRootTenantId().equals(test.getRootTenantId())) continue;
            if (sameLineage(report.getRootTenantId(), frameworkId, test.getFrameworkId(), batch)) {
                return new Comparison(test.getResultCalc(), "PLACEMENT");
            }
        }
        return null;
    }

    /** Chế độ xác nhận "Đã xem" của lớp: OFF (ẩn nút) | OPTIONAL (mặc định) | REQUIRED (nhắc nếu chưa xem). */
    @Transactional(readOnly = true)
    public String acknowledgementModeOf(ClassEntity clazz, Integer rootId) {
        Integer branch = rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
        String mode = academicPolicies.textValue(rootId, branch, clazz.getCourseId(), "OPTIONAL",
                "reportSettings", "workflow", "parentAcknowledgement");
        return List.of("OFF", "OPTIONAL", "REQUIRED").contains(mode) ? mode : "OPTIONAL";
    }

    /** Bộ nhớ tạm trong một lượt dựng nhiều phiếu: số liệu cả lớp tính một lần cho mỗi (lớp, kỳ). */
    public static final class Batch {
        private final Map<String, FrameworkRadar.Aggregate> aggregates = new HashMap<>();
        private final Map<Integer, Definition> definitions = new HashMap<>();
        private final Map<Integer, UUID> lineages = new HashMap<>();
    }

    public Batch batch() {
        return new Batch();
    }

    @Transactional(readOnly = true)
    public Privacy privacyOf(ClassEntity clazz, Integer rootId) {
        Integer branch = rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
        JsonNode privacy = academicPolicies.resolve(rootId, branch, clazz.getCourseId()).policy()
                .path("reportSettings").path("privacy");
        return new Privacy(privacy.path("showClassAverage").asBoolean(false), privacy.path("showRank").asBoolean(false),
                privacy.path("minClassSize").isIntegralNumber() ? Math.max(0, privacy.path("minClassSize").asInt()) : DEFAULT_MIN_CLASS_SIZE);
    }

    /**
     * Phân tích phiếu theo khung. Phiếu theo mẫu cũ (không khung) hoặc chưa có kết quả → rỗng.
     *
     * @param previous kết quả của phiếu đã phát hành kỳ trước (cùng học viên, chương trình), null nếu không có
     */
    @Transactional(readOnly = true)
    public Insights insights(PeriodReport report, ReportRevision.Content content, Comparison previous, Batch batch) {
        ClassEntity clazz = classRepository.findById(report.getClassId()).orElse(null);
        String ackMode = clazz == null ? "OPTIONAL" : acknowledgementModeOf(clazz, report.getRootTenantId());
        if (content.getFrameworkId() == null || content.getFrameworkResults() == null) {
            return new Insights(List.of(), null, null, null, List.of(), ackMode, null);
        }
        Definition definition = batch.definitions.computeIfAbsent(content.getFrameworkId(),
                id -> frameworkService.usableDefinition(report.getRootTenantId(), id));
        Privacy privacy = clazz == null ? new Privacy(false, false, DEFAULT_MIN_CLASS_SIZE) : privacyOf(clazz, report.getRootTenantId());

        Map<String, BigDecimal> classAverage = null;
        Integer classSize = null;
        Integer rank = null;
        Map<String, Double> normalizedAverage = null;
        if (privacy.showClassAverage() || privacy.showRank()) {
            FrameworkRadar.Aggregate aggregate = aggregate(report, content.getFrameworkId(), definition, batch);
            if (aggregate.size() >= Math.max(privacy.minClassSize(), 1)) {
                classSize = aggregate.size();
                if (privacy.showClassAverage()) {
                    classAverage = aggregate.rawAverage();
                    normalizedAverage = aggregate.normalizedAverage();
                }
                if (privacy.showRank()) rank = FrameworkRadar.rank(aggregate, FrameworkRadar.overall(definition, content.getFrameworkResults()));
            }
        }
        return new Insights(FrameworkRadar.axes(definition, content.getFrameworkResults(),
                previous == null ? null : previous.output(), normalizedAverage),
                classAverage, classSize, rank, progress(report, content, definition, batch), ackMode,
                previous == null ? null : previous.kind());
    }

    /** Trung bình của mọi phiếu ĐÃ PHÁT HÀNH cùng lớp, cùng kỳ, cùng khung. */
    private FrameworkRadar.Aggregate aggregate(PeriodReport report, Integer frameworkId, Definition definition, Batch batch) {
        String key = report.getClassId() + ":" + report.getPeriodId() + ":" + frameworkId;
        FrameworkRadar.Aggregate cached = batch.aggregates.get(key);
        if (cached != null) return cached;
        List<PeriodReport> released = reportRepository.findReleasedByClassAndPeriod(report.getClassId(), report.getPeriodId(), LocalDateTime.now());
        List<Output> outputs = revisionRepository.findPublishedSnapshots(released.stream().map(PeriodReport::getId).toList()).stream()
                .map(ReportRevision::getContent)
                .filter(c -> frameworkId.equals(c.getFrameworkId()) && c.getFrameworkResults() != null)
                .map(ReportRevision.Content::getFrameworkResults)
                .toList();
        FrameworkRadar.Aggregate aggregate = FrameworkRadar.aggregate(definition, outputs);
        batch.aggregates.put(key, aggregate);
        return aggregate;
    }

    /**
     * Điểm chung theo thời gian của học viên: mọi bản đã phát hành CÙNG DÒNG KHUNG (đổi phiên bản vẫn so được vì mục nhận diện theo
     * mã), theo thứ tự kỳ; kết thúc ở chính phiếu đang xem.
     */
    private List<ProgressPoint> progress(PeriodReport current, ReportRevision.Content content, Definition definition, Batch batch) {
        UUID lineage = lineageOf(current.getRootTenantId(), content.getFrameworkId(), batch);
        if (lineage == null) return List.of();
        List<PeriodReport> mine = reportRepository.findPublishedForStudent(current.getStudentId(), current.getRootTenantId());
        if (mine.isEmpty()) return List.of();
        Map<Integer, AcademicPeriod> periods = periodRepository.findAllById(
                mine.stream().map(PeriodReport::getPeriodId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(AcademicPeriod::getId, p -> p, (a, b) -> a));
        Map<Integer, ReportRevision> snapshots = revisionRepository.findPublishedSnapshots(mine.stream().map(PeriodReport::getId).toList())
                .stream().collect(Collectors.toMap(ReportRevision::getReportId, r -> r, (a, b) -> a));

        record Point(AcademicPeriod period, Double value) {}
        List<Point> points = new ArrayList<>();
        for (PeriodReport r : mine) {
            ReportRevision snapshot = snapshots.get(r.getId());
            AcademicPeriod period = periods.get(r.getPeriodId());
            if (snapshot == null || period == null) continue;
            ReportRevision.Content c = snapshot.getContent();
            if (c.getFrameworkId() == null || c.getFrameworkResults() == null) continue;
            if (!lineage.equals(lineageOf(r.getRootTenantId(), c.getFrameworkId(), batch))) continue;
            Definition d = batch.definitions.computeIfAbsent(c.getFrameworkId(), id -> frameworkService.usableDefinition(r.getRootTenantId(), id));
            Double overall = FrameworkRadar.overall(d, c.getFrameworkResults());
            if (overall != null) points.add(new Point(period, overall));
        }
        points.sort(Comparator.comparing((Point p) -> p.period().getEndDate()).thenComparing(p -> p.period().getId()));
        return points.stream().map(p -> new ProgressPoint(p.period().getNameI18n(), p.value())).toList();
    }

    /**
     * So sánh các lớp / giáo viên / chi nhánh trong một kỳ (HOC_BA H5): số học viên, số phiếu đã phát hành, điểm chung trung bình và
     * tỉ lệ đủ điều kiện lên level. Chỉ đọc bản chụp đã phát hành. Chi nhánh ({@code branchId} khác null) chỉ thấy lớp của mình.
     *
     * @param groupBy {@code class} (mặc định) | {@code teacher} | {@code branch}
     */
    @Transactional(readOnly = true)
    public List<CompareRow> compare(Integer periodId, String groupBy, Integer rootId, Integer branchId) {
        periodRepository.findById(periodId).filter(p -> rootId.equals(p.getRootTenantId()))
                .orElseThrow(() -> new ResourceNotFoundException("Period not found: " + periodId));
        String mode = groupBy == null ? "class" : groupBy.toLowerCase(Locale.ROOT);
        if (!List.of("class", "teacher", "branch").contains(mode)) mode = "class";
        final String groupMode = mode;
        LocalDateTime now = LocalDateTime.now();
        Map<String, Group> groups = new LinkedHashMap<>();
        Batch batch = batch();
        for (ClassPeriod cp : classPeriodRepository.findByPeriodId(periodId)) {
            ClassEntity clazz = classRepository.findById(cp.getClassId()).orElse(null);
            if (clazz == null || (branchId != null && !branchId.equals(clazz.getPartnerId()))) continue;
            Group group = groups.computeIfAbsent(groupKey(clazz, groupMode), k -> groupOf(clazz, groupMode));
            group.classes++;
            group.students += studentClassRepository.countActiveByClassId(clazz.getId());
            List<PeriodReport> released = reportRepository.findReleasedByClassAndPeriod(clazz.getId(), periodId, now);
            group.released += released.size();
            for (ReportRevision snapshot : revisionRepository.findPublishedSnapshots(released.stream().map(PeriodReport::getId).toList())) {
                ReportRevision.Content c = snapshot.getContent();
                if (c.getFrameworkId() == null || c.getFrameworkResults() == null) continue;
                Definition definition = batch.definitions.computeIfAbsent(c.getFrameworkId(),
                        id -> frameworkService.usableDefinition(rootId, id));
                Double overall = FrameworkRadar.overall(definition, c.getFrameworkResults());
                if (overall != null) {
                    group.overallSum += overall;
                    group.overallCount++;
                }
                boolean usesPromote = definition.classifications().stream()
                        .anyMatch(set -> set.rules().stream().anyMatch(com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ClassRule::promotes));
                if (usesPromote) {
                    group.promoteKnown++;
                    if (c.getFrameworkResults().classifications().values().stream().anyMatch(r -> r.promote())) group.promoted++;
                }
            }
        }
        return groups.values().stream().map(Group::toRow)
                .sorted(Comparator.comparing(CompareRow::label, Comparator.nullsLast(String::compareToIgnoreCase))).toList();
    }

    private static final class Group {
        final String key;
        final Integer refId;
        final String label;
        int classes;
        int students;
        int released;
        double overallSum;
        int overallCount;
        int promoted;
        int promoteKnown;

        Group(String key, Integer refId, String label) {
            this.key = key;
            this.refId = refId;
            this.label = label;
        }

        CompareRow toRow() {
            return new CompareRow(key, refId, label, classes, students, released,
                    overallCount == 0 ? null : BigDecimal.valueOf(overallSum / overallCount).setScale(2, java.math.RoundingMode.HALF_UP).doubleValue(),
                    promoteKnown == 0 ? null : BigDecimal.valueOf(promoted * 100.0 / promoteKnown).setScale(1, java.math.RoundingMode.HALF_UP).doubleValue());
        }
    }

    private static String groupKey(ClassEntity clazz, String mode) {
        return switch (mode) {
            case "teacher" -> "t" + clazz.getTeacherId();
            case "branch" -> "b" + clazz.getPartnerId();
            default -> "c" + clazz.getId();
        };
    }

    private Group groupOf(ClassEntity clazz, String mode) {
        return switch (mode) {
            case "teacher" -> new Group("t" + clazz.getTeacherId(), clazz.getTeacherId(), clazz.getTeacherId() == null ? "—"
                    : teacherRepository.findById(clazz.getTeacherId()).map(Teacher::getFullName).orElse("—"));
            case "branch" -> new Group("b" + clazz.getPartnerId(), clazz.getPartnerId(),
                    partnerRepository.findById(clazz.getPartnerId()).map(Partner::getName).orElse("—"));
            default -> new Group("c" + clazz.getId(), clazz.getId(), clazz.getClassName());
        };
    }

    /** Hai phiên bản khung có cùng dòng khung không (so sánh kỳ trước chỉ có nghĩa trong cùng dòng khung). */
    @Transactional(readOnly = true)
    public boolean sameLineage(Integer rootId, Integer frameworkA, Integer frameworkB, Batch batch) {
        if (frameworkA == null || frameworkB == null) return false;
        if (frameworkA.equals(frameworkB)) return true;
        UUID a = lineageOf(rootId, frameworkA, batch);
        return a != null && a.equals(lineageOf(rootId, frameworkB, batch));
    }

    private UUID lineageOf(Integer rootId, Integer frameworkId, Batch batch) {
        if (frameworkId == null) return null;
        return batch.lineages.computeIfAbsent(frameworkId, id -> frameworkRepository.findById(id)
                .filter(f -> rootId.equals(f.getRootTenantId())).map(AssessmentFramework::getLineageId).orElse(null));
    }
}
