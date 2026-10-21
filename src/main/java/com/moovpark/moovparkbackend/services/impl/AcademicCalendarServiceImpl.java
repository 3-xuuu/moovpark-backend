package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.AcademicCalendarRequests.*;
import com.moovpark.moovparkbackend.dto.response.AcademicCalendarResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.ClassMode;
import com.moovpark.moovparkbackend.models.enums.PeriodStatus;
import com.moovpark.moovparkbackend.models.enums.ReleaseMode;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.AcademicCalendarService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AcademicCalendarServiceImpl implements AcademicCalendarService {

    /** Cây kỳ tối đa 4 tầng (năm → học kỳ → giữa kỳ → …); sâu hơn chỉ làm cây khó đọc và biểu thức khó viết. */
    private static final int MAX_PERIOD_DEPTH = 4;
    private static final int MAX_NAME_LENGTH = 200;

    private final AcademicYearRepository yearRepository;
    private final PeriodTypeRepository typeRepository;
    private final AcademicPeriodRepository periodRepository;
    private final ClassPeriodRepository classPeriodRepository;
    private final ClassRepository classRepository;
    private final CourseRepository courseRepository;
    private final PartnerRepository partnerRepository;
    private final PeriodReportRepository periodReportRepository;
    private final com.moovpark.moovparkbackend.services.AssessmentFrameworkService frameworkService;
    private final com.moovpark.moovparkbackend.services.AcademicPolicyService academicPolicies;
    private final com.moovpark.moovparkbackend.services.ClassGraderService graderService;

    // ═════════════════════════ Năm học ═════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<YearResponse> listYears(Integer rootTenantId) {
        return yearRepository.findByRootTenantIdOrderByStartDateDesc(rootTenantId).stream()
                .map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public YearResponse createYear(Integer rootTenantId, YearRequest request) {
        assertDateRange(request.startDate(), request.endDate());
        AcademicYear year = AcademicYear.builder()
                .rootTenantId(rootTenantId)
                .nameI18n(cleanLabels(request.name()))
                .startDate(request.startDate())
                .endDate(request.endDate())
                .build();
        return toResponse(yearRepository.save(year));
    }

    @Override
    @Transactional
    public YearResponse updateYear(Integer rootTenantId, Integer yearId, YearRequest request) {
        AcademicYear year = findYear(rootTenantId, yearId);
        assertDateRange(request.startDate(), request.endDate());
        // Đổi ngày năm không được làm kỳ đã có trong năm tràn ra ngoài.
        for (AcademicPeriod p : periodRepository.findByRootAndOptionalYear(rootTenantId, yearId)) {
            if (p.getStartDate().isBefore(request.startDate()) || p.getEndDate().isAfter(request.endDate())) {
                throw new BusinessException("A period of this year would fall outside the new dates.");
            }
        }
        year.setNameI18n(cleanLabels(request.name()));
        year.setStartDate(request.startDate());
        year.setEndDate(request.endDate());
        return toResponse(yearRepository.save(year));
    }

    @Override
    @Transactional
    public void deleteYear(Integer rootTenantId, Integer yearId) {
        AcademicYear year = findYear(rootTenantId, yearId);
        if (periodRepository.existsByYearId(yearId)) {
            throw new BusinessException("This year still has periods. Delete them first.");
        }
        yearRepository.delete(year);
    }

    // ═════════════════════════ Loại kỳ ═════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<PeriodTypeResponse> listPeriodTypes(Integer rootTenantId) {
        return typeRepository.findByRootTenantIdOrderBySortOrderAscIdAsc(rootTenantId).stream()
                .map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public PeriodTypeResponse createPeriodType(Integer rootTenantId, PeriodTypeRequest request) {
        String code = request.code().trim();
        if (typeRepository.existsByRootTenantIdAndCode(rootTenantId, code)) {
            throw new BusinessException("A period type with code '%s' already exists.".formatted(code));
        }
        PeriodType type = PeriodType.builder()
                .rootTenantId(rootTenantId)
                .code(code)
                .labelI18n(cleanLabels(request.label()))
                .sortOrder(request.sortOrder() == null ? 0 : request.sortOrder())
                .build();
        return toResponse(typeRepository.save(type));
    }

    @Override
    @Transactional
    public PeriodTypeResponse updatePeriodType(Integer rootTenantId, Integer typeId, PeriodTypeRequest request) {
        PeriodType type = findType(rootTenantId, typeId);
        String code = request.code().trim();
        // Mã được biểu thức khung (H2) tham chiếu nên không đổi sau khi đã có kỳ dùng.
        if (!type.getCode().equals(code)) {
            if (periodRepository.existsByPeriodTypeId(typeId)) {
                throw new BusinessException("The code of a period type that is in use cannot change.");
            }
            if (typeRepository.existsByRootTenantIdAndCode(rootTenantId, code)) {
                throw new BusinessException("A period type with code '%s' already exists.".formatted(code));
            }
            type.setCode(code);
        }
        type.setLabelI18n(cleanLabels(request.label()));
        if (request.sortOrder() != null) type.setSortOrder(request.sortOrder());
        return toResponse(typeRepository.save(type));
    }

    @Override
    @Transactional
    public void deletePeriodType(Integer rootTenantId, Integer typeId) {
        PeriodType type = findType(rootTenantId, typeId);
        if (periodRepository.existsByPeriodTypeId(typeId)) {
            throw new BusinessException("This period type is used by a period.");
        }
        typeRepository.delete(type);
    }

    // ═════════════════════════ Kỳ ═════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<PeriodResponse> listPeriods(Integer rootTenantId, Integer yearId, Integer classId, PeriodStatus status) {
        List<AcademicPeriod> periods = periodRepository.findByRootAndOptionalYear(rootTenantId, yearId);
        if (status != null) {
            periods = periods.stream().filter(p -> p.getStatus() == status).toList();
        }
        if (classId != null) {
            Set<Integer> periodIdsOfClass = classPeriodRepository.findByClassId(classId).stream()
                    .map(ClassPeriod::getPeriodId).collect(Collectors.toSet());
            periods = periods.stream().filter(p -> periodIdsOfClass.contains(p.getId())).toList();
        }
        return toResponses(rootTenantId, periods);
    }

    @Override
    @Transactional(readOnly = true)
    public PeriodResponse getPeriod(Integer rootTenantId, Integer periodId) {
        return toResponses(rootTenantId, List.of(findPeriod(rootTenantId, periodId))).get(0);
    }

    @Override
    @Transactional
    public PeriodResponse createPeriod(Integer rootTenantId, PeriodRequest request) {
        AcademicPeriod period = AcademicPeriod.builder().rootTenantId(rootTenantId).build();
        // Kỳ mới lấy quy trình mặc định từ policy của trung tâm (reportSettings.workflow) khi request không chọn.
        period.setApprovalSteps(academicPolicies.nestedIntValue(rootTenantId, null, null, period.getApprovalSteps(),
                "reportSettings", "workflow", "approvalSteps"));
        period.setReleaseMode(policyReleaseMode(rootTenantId, null, null, period.getReleaseMode()));
        applyPeriod(period, rootTenantId, request);
        AcademicPeriod saved = periodRepository.save(period);
        return toResponses(rootTenantId, List.of(saved)).get(0);
    }

    private ReleaseMode policyReleaseMode(Integer rootId, Integer branchId, Integer courseId, ReleaseMode fallback) {
        String value = academicPolicies.textValue(rootId, branchId, courseId, null, "reportSettings", "workflow", "releaseMode");
        try { return value == null ? fallback : ReleaseMode.valueOf(value); } catch (IllegalArgumentException ex) { return fallback; }
    }

    @Override
    @Transactional
    public PeriodResponse updatePeriod(Integer rootTenantId, Integer periodId, PeriodRequest request) {
        AcademicPeriod period = findPeriod(rootTenantId, periodId);
        assertNotLocked(period);
        applyPeriod(period, rootTenantId, request);
        AcademicPeriod saved = periodRepository.save(period);
        return toResponses(rootTenantId, List.of(saved)).get(0);
    }

    @Override
    @Transactional
    public void deletePeriod(Integer rootTenantId, Integer periodId) {
        AcademicPeriod period = findPeriod(rootTenantId, periodId);
        assertNotLocked(period);
        if (period.getStatus() != PeriodStatus.OPEN) {
            throw new IllegalStateException("Only a period that has not started grading can be deleted.");
        }
        if (periodRepository.existsByParentId(periodId)) {
            throw new BusinessException("This period still has sub-periods. Delete them first.");
        }
        if (periodReportRepository.existsLiveByPeriodId(periodId)) {
            throw new BusinessException("This period already has report cards.");
        }
        periodRepository.delete(period);
    }

    @Override
    @Transactional
    public PeriodResponse changeStatus(Integer rootTenantId, Integer periodId, PeriodStatusRequest request,
                                       Integer actorUserId, boolean owner) {
        AcademicPeriod period = findPeriod(rootTenantId, periodId);
        PeriodStatus from = period.getStatus();
        PeriodStatus to = request.status();
        if (from == to) return toResponses(rootTenantId, List.of(period)).get(0);

        switch (from) {
            case OPEN -> {
                if (to != PeriodStatus.GRADING) {
                    throw new BusinessException("A period must go through grading before it can be locked.");
                }
            }
            case GRADING -> {
                if (to == PeriodStatus.LOCKED) {
                    closeUnfinishedReports(period, Boolean.TRUE.equals(request.markUnfinishedNotReleased()));
                    period.setLockedAt(LocalDateTime.now());
                    period.setLockedByUserId(actorUserId);
                }
            }
            case LOCKED -> {
                // Mở khoá là hành động nhạy cảm: học bạ đã chốt có thể bị sửa. Chỉ chủ trung tâm, có lý do để lại dấu vết.
                if (!owner) {
                    throw new ForbiddenException("Only the center owner can unlock a locked period.");
                }
                if (to != PeriodStatus.GRADING) {
                    throw new BusinessException("A locked period can only be reopened for grading.");
                }
                if (request.reason() == null || request.reason().isBlank()) {
                    throw new BusinessException("A reason is required to unlock a period.");
                }
                period.setUnlockReason(request.reason().trim());
                period.setLockedAt(null);
                period.setLockedByUserId(null);
            }
        }
        if (from == PeriodStatus.OPEN && to == PeriodStatus.GRADING) {
            lockFrameworks(period, rootTenantId);
            graderService.carryOver(period, rootTenantId);   // Q9: giáo viên môn kế thừa từ kỳ trước cùng dòng khung
        }
        period.setStatus(to);
        return toResponses(rootTenantId, List.of(periodRepository.save(period))).get(0);
    }

    /**
     * Kỳ sang GRADING: chốt khung đánh giá cho từng lớp từ khung đã công bố của khoá (Q8). Từ đây phiếu của lớp tính theo đúng
     * phiên bản này dù khung có phiên bản mới. Lớp đã có khung, hoặc không có khung nào khớp, giữ nguyên (phiếu theo mẫu cũ).
     */
    private void lockFrameworks(AcademicPeriod period, Integer rootTenantId) {
        for (ClassPeriod classPeriod : classPeriodRepository.findByPeriodId(period.getId())) {
            if (classPeriod.getFrameworkId() != null) continue;
            Integer courseId = classRepository.findById(classPeriod.getClassId()).map(ClassEntity::getCourseId).orElse(null);
            frameworkService.resolvePublishedFor(rootTenantId, courseId).ifPresent(id -> {
                classPeriod.setFrameworkId(id);
                classPeriodRepository.save(classPeriod);
            });
        }
    }

    /**
     * Khoá kỳ khi còn phiếu chưa duyệt xong: người khoá phải chọn — hoặc huỷ khoá (409) để duyệt tiếp, hoặc đánh dấu các
     * phiếu đó "không phát hành" (luật 6). Không âm thầm bỏ phiếu.
     */
    private void closeUnfinishedReports(AcademicPeriod period, boolean markNotReleased) {
        List<PeriodReport> unfinished = periodReportRepository.findUnfinishedByPeriod(period.getId());
        if (unfinished.isEmpty()) return;
        if (!markNotReleased) {
            throw new IllegalStateException(
                    "%d report card(s) are not approved yet. Approve them or choose to leave them unreleased."
                            .formatted(unfinished.size()));
        }
        unfinished.forEach(r -> r.setNotReleased(true));
        periodReportRepository.saveAll(unfinished);
    }

    // ═════════════════════════ Lớp thuộc kỳ ═════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<PeriodClassResponse> listPeriodClasses(Integer rootTenantId, Integer periodId,
                                                       Predicate<Integer> branchVisible) {
        findPeriod(rootTenantId, periodId);
        List<Integer> classIds = classPeriodRepository.findByPeriodId(periodId).stream()
                .map(ClassPeriod::getClassId).toList();
        if (classIds.isEmpty()) return List.of();
        List<ClassEntity> classes = classRepository.findAllById(classIds).stream()
                .filter(c -> branchVisible == null || branchVisible.test(c.getPartnerId()))
                .sorted(Comparator.comparing(ClassEntity::getClassName, Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();
        return toClassResponses(periodId, classes);
    }

    @Override
    @Transactional
    public List<PeriodClassResponse> addClasses(Integer rootTenantId, Integer periodId, PeriodClassesRequest request) {
        AcademicPeriod period = findPeriod(rootTenantId, periodId);
        assertNotLocked(period);
        // Tập lớp của kỳ chốt từ lúc kỳ sang GRADING (H2 chốt khung đánh giá theo từng lớp): chỉ đổi khi kỳ còn OPEN.
        if (period.getStatus() != PeriodStatus.OPEN) {
            throw new IllegalStateException("Classes can only be added or removed while the period is open.");
        }
        List<ClassEntity> classes = new ArrayList<>();
        for (Integer classId : new LinkedHashSet<>(request.classIds())) {
            ClassEntity clazz = classRepository.findById(classId)
                    .filter(c -> rootTenantId.equals(rootOf(c)))
                    // Cùng thông điệp với lớp không tồn tại: không lộ lớp của trung tâm khác.
                    .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
            // Phiếu kỳ lấy khung đánh giá theo khoá của lớp (plan Q8) nên lớp phải có khoá.
            if (clazz.getCourseId() == null) {
                throw new BusinessException("Class '%s' is not linked to a course.".formatted(clazz.getClassName()));
            }
            if (classPeriodRepository.findByClassIdAndPeriodId(classId, periodId).isEmpty()) {
                classPeriodRepository.save(ClassPeriod.builder().classId(classId).periodId(periodId).build());
            }
            classes.add(clazz);
        }
        return toClassResponses(periodId, classes);
    }

    @Override
    @Transactional
    public void removeClass(Integer rootTenantId, Integer periodId, Integer classId) {
        AcademicPeriod period = findPeriod(rootTenantId, periodId);
        assertNotLocked(period);
        if (period.getStatus() != PeriodStatus.OPEN) {
            throw new IllegalStateException("Classes can only be added or removed while the period is open.");
        }
        if (periodReportRepository.existsLiveByPeriodIdAndClassId(periodId, classId)) {
            throw new BusinessException("This class already has report cards in the period.");
        }
        ClassPeriod link = classPeriodRepository.findByClassIdAndPeriodId(classId, periodId)
                .orElseThrow(() -> new ResourceNotFoundException("This class is not in the period."));
        classPeriodRepository.delete(link);
    }

    @Override
    @Transactional
    public void syncClassPeriod(ClassEntity clazz) {
        if (clazz.getClassMode() != ClassMode.COHORT || clazz.getCourseId() == null
                || clazz.getStartDate() == null || clazz.getEndDate() == null) {
            return;
        }
        Partner branch = partnerRepository.findById(clazz.getPartnerId()).orElse(null);
        if (branch == null || branch.resolveTenantRootId() == null) return;
        Integer rootId = branch.resolveTenantRootId();
        String lang = rootLang(rootId);
        String name = clazz.getClassName().length() > MAX_NAME_LENGTH
                ? clazz.getClassName().substring(0, MAX_NAME_LENGTH) : clazz.getClassName();

        Optional<AcademicPeriod> existing = periodRepository.findBySourceClassId(clazz.getId());
        if (existing.isPresent()) {
            AcademicPeriod period = existing.get();
            // Kỳ đã sang chấm / khoá thì ngày và tên đã là một phần của học bạ: lớp đổi ngày không kéo theo.
            if (period.getStatus() != PeriodStatus.OPEN) return;
            Map<String, String> names = new LinkedHashMap<>(period.getNameI18n());
            names.put(lang, name);
            period.setNameI18n(names);
            period.setStartDate(clazz.getStartDate());
            period.setEndDate(clazz.getEndDate());
            periodRepository.save(period);
            return;
        }
        // Lớp đã được xếp vào một kỳ (do trung tâm tự tạo) thì không sinh thêm kỳ riêng.
        if (!classPeriodRepository.findByClassId(clazz.getId()).isEmpty()) return;

        PeriodType type = typeRepository.findByRootTenantIdAndCode(rootId, PeriodType.COURSE_CODE)
                .orElseGet(() -> typeRepository.save(PeriodType.builder()
                        .rootTenantId(rootId)
                        .code(PeriodType.COURSE_CODE)
                        .labelI18n(Map.of("vi", "Khoá học", "en", "Course"))
                        .sortOrder(1000)
                        .build()));
        Integer branchId = rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
        AcademicPeriod period = periodRepository.save(AcademicPeriod.builder()
                .rootTenantId(rootId)
                .approvalSteps(academicPolicies.nestedIntValue(rootId, branchId, clazz.getCourseId(), 1,
                        "reportSettings", "workflow", "approvalSteps"))
                .releaseMode(policyReleaseMode(rootId, branchId, clazz.getCourseId(), ReleaseMode.ON_APPROVE))
                .periodTypeId(type.getId())
                .nameI18n(new LinkedHashMap<>(Map.of(lang, name)))
                .startDate(clazz.getStartDate())
                .endDate(clazz.getEndDate())
                .sourceClassId(clazz.getId())
                .build());
        classPeriodRepository.save(ClassPeriod.builder().classId(clazz.getId()).periodId(period.getId()).build());
    }

    // ═════════════════════════ Helpers ═════════════════════════

    /** Kiểm và ghi các trường của kỳ từ request (dùng chung tạo / sửa). */
    private void applyPeriod(AcademicPeriod period, Integer rootTenantId, PeriodRequest request) {
        assertDateRange(request.startDate(), request.endDate());
        findType(rootTenantId, request.periodTypeId());

        Integer yearId = request.yearId();
        AcademicPeriod parent = null;
        if (request.parentId() != null) {
            parent = findPeriod(rootTenantId, request.parentId());
            assertNotLocked(parent);
            if (period.getId() != null) assertNoCycle(period.getId(), parent);
            assertDepth(parent);
            // Kỳ con luôn cùng năm với kỳ cha; client không gửi năm thì kế thừa.
            if (yearId != null && !Objects.equals(yearId, parent.getYearId())) {
                throw new BusinessException("A sub-period must be in the same year as its parent.");
            }
            yearId = parent.getYearId();
            if (request.startDate().isBefore(parent.getStartDate()) || request.endDate().isAfter(parent.getEndDate())) {
                throw new BusinessException("A sub-period must fall within the dates of its parent period.");
            }
        }
        if (yearId != null) {
            AcademicYear year = findYear(rootTenantId, yearId);
            if (request.startDate().isBefore(year.getStartDate()) || request.endDate().isAfter(year.getEndDate())) {
                throw new BusinessException("A period must fall within the dates of its academic year.");
            }
        }
        // Kỳ có kỳ con: đổi ngày không được làm kỳ con tràn ra ngoài.
        if (period.getId() != null) {
            for (AcademicPeriod child : periodRepository.findByParentId(period.getId())) {
                if (child.getStartDate().isBefore(request.startDate()) || child.getEndDate().isAfter(request.endDate())) {
                    throw new BusinessException("A sub-period would fall outside the new dates.");
                }
            }
        }
        period.setYearId(yearId);
        period.setParentId(parent == null ? null : parent.getId());
        period.setPeriodTypeId(request.periodTypeId());
        period.setNameI18n(cleanLabels(request.name()));
        period.setStartDate(request.startDate());
        period.setEndDate(request.endDate());
        period.setGradingDueAt(request.gradingDueAt());
        period.setReleaseAt(request.releaseAt());
        applyWorkflow(period, request);
    }

    /**
     * Quy trình duyệt của kỳ. Đổi số bước / cách công bố giữa chừng làm phiếu đang chờ duyệt lệch bước, nên chỉ được
     * chọn khi kỳ còn OPEN (chưa ai chấm); null = giữ nguyên.
     */
    private void applyWorkflow(AcademicPeriod period, PeriodRequest request) {
        boolean isNew = period.getId() == null;
        int steps = request.approvalSteps() != null ? request.approvalSteps() : period.getApprovalSteps();
        ReleaseMode mode = request.releaseMode() != null ? request.releaseMode() : period.getReleaseMode();
        if (!isNew && period.getStatus() != PeriodStatus.OPEN
                && (steps != period.getApprovalSteps() || mode != period.getReleaseMode())) {
            throw new IllegalStateException("The approval workflow can only change while the period is open.");
        }
        period.setApprovalSteps(steps);
        period.setReleaseMode(mode);
    }

    private void assertNoCycle(Integer periodId, AcademicPeriod parent) {
        AcademicPeriod cursor = parent;
        for (int i = 0; cursor != null && i <= MAX_PERIOD_DEPTH + 1; i++) {
            if (periodId.equals(cursor.getId())) {
                throw new BusinessException("A period cannot be placed under itself or its own sub-period.");
            }
            cursor = cursor.getParentId() == null ? null : periodRepository.findById(cursor.getParentId()).orElse(null);
        }
    }

    private void assertDepth(AcademicPeriod parent) {
        int depth = 1;
        AcademicPeriod cursor = parent;
        while (cursor.getParentId() != null && depth <= MAX_PERIOD_DEPTH) {
            cursor = periodRepository.findById(cursor.getParentId()).orElse(null);
            if (cursor == null) break;
            depth++;
        }
        if (depth >= MAX_PERIOD_DEPTH) {
            throw new BusinessException("Periods can be nested at most %d levels deep.".formatted(MAX_PERIOD_DEPTH));
        }
    }

    private void assertNotLocked(AcademicPeriod period) {
        if (period.isLocked()) {
            throw new IllegalStateException("This period is locked.");
        }
    }

    private void assertDateRange(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw new BusinessException("The end date cannot be before the start date.");
        }
    }

    /** Bỏ nhãn rỗng, cắt khoảng trắng, giới hạn độ dài; phải còn ít nhất một ngôn ngữ. */
    private Map<String, String> cleanLabels(Map<String, String> raw) {
        Map<String, String> out = new LinkedHashMap<>();
        if (raw != null) {
            raw.forEach((lang, text) -> {
                if (lang == null || lang.isBlank() || lang.length() > 12 || text == null || text.isBlank()) return;
                String t = text.trim();
                out.put(lang.trim().toLowerCase(Locale.ROOT), t.length() > MAX_NAME_LENGTH ? t.substring(0, MAX_NAME_LENGTH) : t);
            });
        }
        if (out.isEmpty()) {
            throw new BusinessException("A name in at least one language is required.");
        }
        return out;
    }

    private String rootLang(Integer rootId) {
        return partnerRepository.findById(rootId)
                .map(Partner::getSourceLang)
                .filter(l -> l != null && !l.isBlank())
                .orElse("vi");
    }

    private Integer rootOf(ClassEntity clazz) {
        return partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
    }

    private AcademicYear findYear(Integer rootTenantId, Integer id) {
        return yearRepository.findByIdAndRootTenantId(id, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Academic year not found: " + id));
    }

    private PeriodType findType(Integer rootTenantId, Integer id) {
        return typeRepository.findByIdAndRootTenantId(id, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Period type not found: " + id));
    }

    @Override
    @Transactional
    public void setClassFramework(Integer rootTenantId, Integer periodId, Integer classId, Integer frameworkId) {
        AcademicPeriod period = findPeriod(rootTenantId, periodId);
        assertNotLocked(period);
        ClassPeriod classPeriod = classPeriodRepository.findByClassIdAndPeriodId(classId, periodId)
                .orElseThrow(() -> new BusinessException("This class does not belong to the period."));
        // Phiếu đã tạo theo khung cũ thì không đổi khung của lớp: điểm đã nhập gắn với mục của khung đó.
        if (periodReportRepository.existsLiveByPeriodIdAndClassId(periodId, classId)) {
            throw new IllegalStateException("This class already has report cards in the period, so its framework can no longer change.");
        }
        // Khung phải thuộc trung tâm và đã công bố (không phải nháp); lỗi tương ứng do dịch vụ khung ném.
        if (frameworkId != null) frameworkService.usableDefinition(rootTenantId, frameworkId);
        if (!Objects.equals(classPeriod.getFrameworkId(), frameworkId)) graderService.clear(classId, periodId);   // môn đổi theo khung
        classPeriod.setFrameworkId(frameworkId);
        classPeriodRepository.save(classPeriod);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Integer> classFrameworkId(Integer rootTenantId, Integer periodId, Integer classId) {
        findPeriod(rootTenantId, periodId);
        return classPeriodRepository.findByClassIdAndPeriodId(classId, periodId).map(ClassPeriod::getFrameworkId);
    }

    private AcademicPeriod findPeriod(Integer rootTenantId, Integer id) {
        return periodRepository.findByIdAndRootTenantId(id, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Academic period not found: " + id));
    }

    private YearResponse toResponse(AcademicYear y) {
        return new YearResponse(y.getId(), y.getNameI18n(), y.getStartDate(), y.getEndDate());
    }

    private PeriodTypeResponse toResponse(PeriodType t) {
        return new PeriodTypeResponse(t.getId(), t.getCode(), t.getLabelI18n(), t.getSortOrder());
    }

    /** Kỳ → response cho cả lô: loại kỳ và số lớp mỗi thứ 1 câu truy vấn, không N+1. */
    private List<PeriodResponse> toResponses(Integer rootTenantId, List<AcademicPeriod> periods) {
        if (periods.isEmpty()) return List.of();
        Map<Integer, String> typeCodes = typeRepository.findByRootTenantIdOrderBySortOrderAscIdAsc(rootTenantId).stream()
                .collect(Collectors.toMap(PeriodType::getId, PeriodType::getCode));
        Map<Integer, Long> classCounts = new HashMap<>();
        for (Object[] row : classPeriodRepository.countGroupedByPeriodIdIn(
                periods.stream().map(AcademicPeriod::getId).toList())) {
            classCounts.put((Integer) row[0], (Long) row[1]);
        }
        return periods.stream().map(p -> new PeriodResponse(
                p.getId(), p.getYearId(), p.getParentId(), p.getPeriodTypeId(), typeCodes.get(p.getPeriodTypeId()),
                p.getNameI18n(), p.getStartDate(), p.getEndDate(), p.getGradingDueAt(), p.getReleaseAt(),
                p.getStatus(), p.getApprovalSteps(), p.getReleaseMode(), p.getLockedAt(), p.getUnlockReason(), p.getSourceClassId(),
                classCounts.getOrDefault(p.getId(), 0L))).toList();
    }

    private List<PeriodClassResponse> toClassResponses(Integer periodId, List<ClassEntity> classes) {
        Map<Integer, Integer> frameworks = new HashMap<>();
        for (ClassPeriod cp : classPeriodRepository.findByPeriodId(periodId)) {
            if (cp.getFrameworkId() != null) frameworks.put(cp.getClassId(), cp.getFrameworkId());
        }
        Set<Integer> courseIds = classes.stream().map(ClassEntity::getCourseId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Integer, String> titles = courseIds.isEmpty() ? Map.of()
                : courseRepository.findAllById(courseIds).stream()
                .collect(Collectors.toMap(Course::getId, c -> c.getTitle() == null ? "" : c.getTitle()));
        return classes.stream().map(c -> new PeriodClassResponse(
                c.getId(), c.getClassName(), c.getPartnerId(), c.getCourseId(),
                c.getCourseId() == null ? null : titles.get(c.getCourseId()),
                c.getStartDate(), c.getEndDate(), c.getClassMode(), frameworks.get(c.getId()))).toList();
    }
}
