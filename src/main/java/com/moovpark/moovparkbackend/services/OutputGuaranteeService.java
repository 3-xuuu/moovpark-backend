package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moovpark.moovparkbackend.dto.request.GuaranteeRequests.OutcomeRequest;
import com.moovpark.moovparkbackend.dto.response.ClassEndResponses.StudentEndRow;
import com.moovpark.moovparkbackend.dto.response.GuaranteeResponses.GuaranteeDto;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.OutputGuarantee;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.GuaranteeStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.OutputGuaranteeRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * Cam kết đầu ra (docs/VONG_DOI_HOC_VIEN_PLAN.md L4, §4.5). Khoá bật {@code guarantee.enabled} trong academic policy thì mỗi học viên
 * được chốt hoàn thành có một cam kết: điều kiện đo được từ dữ liệu hệ thống (chuyên cần, % bài tập đã nộp, mức xếp loại phiếu kỳ cuối)
 * được chụp lại lúc chốt; trung tâm ghi kết quả đầu ra thật (vd. điểm IELTS) trước hạn. Chưa đạt mà đủ điều kiện → quyền học lại
 * miễn phí (xếp lớp 0 đồng). Mơ hồ là nguồn tranh chấp phổ biến của "cam kết đầu ra", nên mỗi điều kiện hụt đều được ghi rõ.
 *
 * <p>Policy ({@code guarantee.*}): {@code enabled}, {@code minAttendancePct} (mặc định bằng ngưỡng hoàn thành), {@code minHomeworkPct}
 * (0 = không đòi), {@code requiredClassificationCodes}, {@code resultDeadlineMonths} (mặc định 3, tính từ ngày bế giảng),
 * {@code retakeValidDays} (mặc định 180).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutputGuaranteeService {

    static final int DEFAULT_RESULT_DEADLINE_MONTHS = 3;
    static final int DEFAULT_RETAKE_VALID_DAYS = 180;
    /** Nhắc phụ huynh và học vụ khi còn ngần này ngày tới hạn nộp kết quả. */
    static final int REMINDER_DAYS = 14;

    private final OutputGuaranteeRepository repository;
    private final ClassRepository classRepository;
    private final StudentRepository studentRepository;
    private final PartnerRepository partnerRepository;
    private final ParentRepository parentRepository;
    private final AcademicPolicyService academicPolicies;
    private final RegistrationService registrationService;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final TenantClock clock;
    private final HomeworkStatsService homeworkStats;
    private final EnrollmentTerms enrollmentTerms;

    /** Điều kiện của cam kết theo policy của lớp; {@code enabled=false} khi khoá không bật cam kết. */
    record Terms(boolean enabled, int minAttendancePct, int minHomeworkPct, List<String> requiredCodes,
                 int deadlineMonths, int retakeValidDays) {}

    Terms termsFor(ClassEntity clazz, Integer rootId) {
        return termsFor(clazz, rootId, null);
    }

    /** Điều kiện cam kết của MỘT học viên: theo điều khoản lúc đăng ký của ghi danh, không theo chính sách hiện hành (A7-02). */
    Terms termsFor(ClassEntity clazz, Integer rootId, Integer studentId) {
        Integer branch = branchOf(clazz, rootId);
        var terms = enrollmentTerms.of(studentId, clazz.getId(), rootId, branch, clazz.getCourseId());
        boolean enabled = terms.boolValue("guarantee", "enabled", false);
        int completionMin = terms.intValue("completion", "minAttendancePct", ClassEndService.DEFAULT_MIN_ATTENDANCE_PCT);
        return new Terms(enabled,
                terms.intValue("guarantee", "minAttendancePct", completionMin),
                terms.intValue("guarantee", "minHomeworkPct", 0),
                terms.stringList("guarantee", "requiredClassificationCodes"),
                terms.intValue("guarantee", "resultDeadlineMonths", DEFAULT_RESULT_DEADLINE_MONTHS),
                terms.intValue("guarantee", "retakeValidDays", DEFAULT_RETAKE_VALID_DAYS));
    }

    // ───────────────────────── mở / dọn khi chốt kết quả ─────────────────────────

    /**
     * Mở (hoặc làm mới) cam kết của học viên vừa được chốt COMPLETED. Không làm gì khi khoá không bật cam kết. Cam kết đã có kết quả
     * (không còn TRACKING) giữ nguyên: chốt lại kết quả cuối khoá không được xoá đầu ra đã ghi.
     */
    @Transactional
    public void track(ClassEntity clazz, Integer rootId, StudentEndRow row) {
        Terms terms = termsFor(clazz, rootId, row.studentId());
        if (!terms.enabled()) return;
        Double homeworkPct = homeworkPct(clazz.getId(), row.studentId());
        JsonNode conditions = evaluate(terms, row, homeworkPct);
        boolean met = conditions.path("failed").isEmpty();

        OutputGuarantee guarantee = repository.findByStudentIdAndClassId(row.studentId(), clazz.getId()).orElse(null);
        if (guarantee != null) {
            if (guarantee.getStatus() == GuaranteeStatus.TRACKING) {
                guarantee.setConditions(conditions);
                guarantee.setConditionsMet(met);
                repository.save(guarantee);
            }
            return;
        }
        LocalDate base = clazz.getEndDate() != null ? clazz.getEndDate() : clock.today(rootId);
        guarantee = repository.save(OutputGuarantee.builder().rootTenantId(rootId).studentId(row.studentId())
                .classId(clazz.getId()).conditionsMet(met).conditions(conditions)
                .resultDeadline(base.plusMonths(Math.max(1, terms.deadlineMonths()))).build());
        notifyParent(guarantee, clazz, ParentNotificationI18n.Key.GUARANTEE_OPENED_BODY, guarantee.getResultDeadline());
    }

    /** Học viên bị chốt lại thành chưa hoàn thành: cam kết còn chờ kết quả không còn nghĩa, xoá đi. */
    @Transactional
    public void discardTracking(Integer studentId, Integer classId) {
        repository.findByStudentIdAndClassId(studentId, classId)
                .filter(g -> g.getStatus() == GuaranteeStatus.TRACKING)
                .ifPresent(repository::delete);
    }

    /**
     * Đánh giá từng điều kiện. {@code failed} chỉ chứa điều kiện đã bật mà học viên hụt; điều kiện không đo được (lớp chưa có buổi nào,
     * chưa giao bài nào) không tính là hụt.
     */
    static JsonNode evaluate(Terms terms, StudentEndRow row, Double homeworkPct) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        ArrayNode failed = node.putArray("failed");

        node.put("minAttendancePct", terms.minAttendancePct());
        if (row.attendancePct() != null) node.put("attendancePct", row.attendancePct());
        if (row.attendancePct() != null && row.attendancePct() < terms.minAttendancePct()) failed.add("ATTENDANCE");

        if (terms.minHomeworkPct() > 0) {
            node.put("minHomeworkPct", terms.minHomeworkPct());
            if (homeworkPct != null) node.put("homeworkPct", homeworkPct);
            if (homeworkPct != null && homeworkPct < terms.minHomeworkPct()) failed.add("HOMEWORK");
        }

        if (!terms.requiredCodes().isEmpty()) {
            ArrayNode codes = node.putArray("requiredClassificationCodes");
            terms.requiredCodes().forEach(codes::add);
            if (row.classificationLevel() != null) node.put("classificationLevel", row.classificationLevel());
            boolean approved = "APPROVED".equals(row.finalReportStatus());
            boolean matches = approved && row.classificationLevel() != null
                    && terms.requiredCodes().stream().anyMatch(code -> code.equalsIgnoreCase(row.classificationLevel()));
            if (!matches) failed.add("CLASSIFICATION");
        }
        node.put("retakeValidDays", terms.retakeValidDays());
        return node;
    }

    // ───────────────────────── nhân viên ─────────────────────────

    @Transactional(readOnly = true)
    public List<GuaranteeDto> list(Integer rootId, Integer branchId, Integer classId, GuaranteeStatus status) {
        List<OutputGuarantee> rows = classId != null
                ? repository.findByClassIdOrderByIdAsc(classId)
                : repository.findByRootTenantIdOrderByResultDeadlineAsc(rootId);
        return rows.stream()
                .filter(g -> rootId.equals(g.getRootTenantId()))
                .filter(g -> status == null || g.getStatus() == status)
                .filter(g -> branchId == null || inBranch(g, branchId))
                .map(this::toDto).toList();
    }

    /** Ghi kết quả đầu ra. Chỉ ghi được khi cam kết còn chờ kết quả và chưa quá hạn nộp. */
    @Transactional
    public GuaranteeDto recordOutcome(Integer id, OutcomeRequest request, Integer rootId, Integer branchId, Integer actorUserId) {
        OutputGuarantee guarantee = owned(id, rootId, branchId);
        if (guarantee.getStatus() != GuaranteeStatus.TRACKING) {
            throw new BusinessException("GUARANTEE_NOT_TRACKING", "The result of this guarantee has already been recorded.");
        }
        LocalDate today = clock.today(rootId);
        if (today.isAfter(guarantee.getResultDeadline())) {
            throw new BusinessException("GUARANTEE_DEADLINE_PASSED", "The deadline to submit the result has passed.");
        }
        guarantee.setResultRecordedAt(java.time.LocalDateTime.now());
        guarantee.setResultNote(blankToNull(request.note()));
        guarantee.setResultEvidenceUrl(blankToNull(request.evidenceUrl()));
        guarantee.setResultByUserId(actorUserId);
        ClassEntity clazz = classRepository.findById(guarantee.getClassId()).orElse(null);
        if (Boolean.TRUE.equals(request.achieved())) {
            guarantee.setStatus(GuaranteeStatus.ACHIEVED);
            repository.save(guarantee);
            notifyParent(guarantee, clazz, ParentNotificationI18n.Key.GUARANTEE_ACHIEVED_BODY);
        } else if (guarantee.isConditionsMet()) {
            int validDays = Math.max(1, guarantee.getConditions().path("retakeValidDays").asInt(DEFAULT_RETAKE_VALID_DAYS));
            guarantee.setStatus(GuaranteeStatus.RETAKE_GRANTED);
            guarantee.setRetakeValidUntil(today.plusDays(validDays));
            repository.save(guarantee);
            notifyParent(guarantee, clazz, ParentNotificationI18n.Key.GUARANTEE_RETAKE_BODY, guarantee.getRetakeValidUntil());
        } else {
            guarantee.setStatus(GuaranteeStatus.NOT_ELIGIBLE);
            repository.save(guarantee);
            notifyParent(guarantee, clazz, ParentNotificationI18n.Key.GUARANTEE_NOT_ELIGIBLE_BODY);
        }
        return toDto(guarantee);
    }

    /**
     * Dùng quyền học lại: xếp học viên vào lớp {@code classId} không thu tiền. Lớp phải cùng khoá với lớp đã cam kết (học lại đúng cái
     * đã học). Lỗi bất kỳ (lớp đầy, lớp đóng, đã đăng ký) → cả giao dịch rollback, quyền học lại vẫn còn.
     */
    @Transactional
    public GuaranteeDto redeem(Integer id, Integer classId, Integer rootId, Integer branchId, Integer actorUserId) {
        OutputGuarantee guarantee = owned(id, rootId, branchId);
        if (guarantee.getStatus() != GuaranteeStatus.RETAKE_GRANTED) {
            throw new BusinessException("GUARANTEE_NO_RETAKE", "This guarantee has no free retake to use.");
        }
        if (guarantee.getRetakeValidUntil() == null || clock.today(rootId).isAfter(guarantee.getRetakeValidUntil())) {
            throw new BusinessException("GUARANTEE_RETAKE_EXPIRED", "The free retake has expired.");
        }
        ClassEntity original = classRepository.findById(guarantee.getClassId()).orElseThrow();
        ClassEntity target = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        if (!rootId.equals(rootOf(target)) || (branchId != null && !branchId.equals(target.getPartnerId()))) {
            throw new ResourceNotFoundException("Class not found: " + classId);
        }
        if (original.getCourseId() != null && !original.getCourseId().equals(target.getCourseId())) {
            throw new BusinessException("GUARANTEE_RETAKE_SAME_COURSE", "A free retake must be in a class of the same course.");
        }
        Integer registrationId = registrationService.enrollWithoutPayment(guarantee.getStudentId(), classId,
                "Output guarantee retake of " + (original.getClassName() == null ? original.getId() : original.getClassName()),
                actorUserId);
        guarantee.setStatus(GuaranteeStatus.REDEEMED);
        guarantee.setRetakeRegistrationId(registrationId);
        repository.save(guarantee);
        return toDto(guarantee);
    }

    // ───────────────────────── phụ huynh ─────────────────────────

    @Transactional(readOnly = true)
    public List<GuaranteeDto> forParent(Integer parentId) {
        List<Integer> children = studentRepository.findByParentId(parentId).stream().map(Student::getId).toList();
        if (children.isEmpty()) return List.of();
        return repository.findByStudentIdInOrderByResultDeadlineAsc(children).stream().map(this::toDto).toList();
    }

    // ───────────────────────── job ─────────────────────────

    /** Quá hạn nộp kết quả hoặc quá hạn dùng quyền học lại → EXPIRED. @return số cam kết đã hết hạn */
    @Transactional
    public int expireDue(LocalDate today) {
        int expired = 0;
        for (OutputGuarantee g : repository.findByStatusAndResultDeadlineBefore(GuaranteeStatus.TRACKING, today)) {
            g.setStatus(GuaranteeStatus.EXPIRED);
            repository.save(g);
            expired++;
        }
        for (OutputGuarantee g : repository.findByStatusAndRetakeValidUntilBefore(GuaranteeStatus.RETAKE_GRANTED, today)) {
            g.setStatus(GuaranteeStatus.EXPIRED);
            repository.save(g);
            expired++;
        }
        return expired;
    }

    /** Nhắc phụ huynh và học vụ một lần khi cam kết còn {@link #REMINDER_DAYS} ngày tới hạn nộp kết quả. @return số cam kết đã nhắc */
    @Transactional
    public int remindDue(LocalDate today) {
        int reminded = 0;
        for (OutputGuarantee g : repository.findByStatusAndResultDeadlineBetweenAndDeadlineRemindedAtIsNull(
                GuaranteeStatus.TRACKING, today, today.plusDays(REMINDER_DAYS))) {
            ClassEntity clazz = classRepository.findById(g.getClassId()).orElse(null);
            notifyParent(g, clazz, ParentNotificationI18n.Key.GUARANTEE_DEADLINE_BODY, g.getResultDeadline());
            try {
                String student = studentRepository.findById(g.getStudentId()).map(Student::getFullName).orElse("");
                notificationService.notifyStaffRole(g.getRootTenantId(), StaffRole.ACADEMIC, StaffNotice.GUARANTEE_DUE,
                        student + " — " + (clazz == null || clazz.getClassName() == null ? "" : clazz.getClassName()),
                        "/admin/classes");
            } catch (Exception ex) {
                log.warn("Guarantee staff reminder failed ({}): {}", g.getId(), ex.getMessage());
            }
            g.setDeadlineRemindedAt(java.time.LocalDateTime.now());
            repository.save(g);
            reminded++;
        }
        return reminded;
    }

    // ───────────────────────── nội bộ ─────────────────────────

    /** % bài tập đã nộp của học viên trong lớp (cả khoá); null khi lớp chưa giao bài nào. */
    Double homeworkPct(Integer classId, Integer studentId) {
        BigDecimal pct = homeworkStats.submittedPct(classId, studentId, null, null);
        return pct == null ? null : pct.setScale(1, java.math.RoundingMode.HALF_UP).doubleValue();
    }

    private void notifyParent(OutputGuarantee guarantee, ClassEntity clazz, ParentNotificationI18n.Key bodyKey, Object... extra) {
        try {
            Student student = studentRepository.findById(guarantee.getStudentId()).orElse(null);
            if (student == null || student.getParentId() == null) return;
            var parent = parentRepository.findById(student.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return;
            String lang = tenantLanguageService.uiLangFor(guarantee.getRootTenantId());
            Object[] args = new Object[extra.length + 1];
            args[0] = clazz == null || clazz.getClassName() == null ? "" : clazz.getClassName();
            System.arraycopy(extra, 0, args, 1, extra.length);
            notificationService.notifyParentUser(guarantee.getRootTenantId(), parent.getUserId(),
                    ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.GUARANTEE_TITLE),
                    ParentNotificationI18n.t(lang, bodyKey, args), null);
        } catch (Exception ex) {
            log.warn("Guarantee notification failed ({}): {}", guarantee.getId(), ex.getMessage());
        }
    }

    private GuaranteeDto toDto(OutputGuarantee g) {
        Student student = studentRepository.findById(g.getStudentId()).orElse(null);
        ClassEntity clazz = classRepository.findById(g.getClassId()).orElse(null);
        return new GuaranteeDto(g.getId(), g.getStudentId(), student == null ? null : student.getFullName(), g.getClassId(),
                clazz == null ? null : clazz.getClassName(), g.getStatus(), g.isConditionsMet(), g.getConditions(),
                g.getResultDeadline(), g.getResultRecordedAt(), g.getResultNote(), g.getResultEvidenceUrl(),
                g.getRetakeValidUntil(), g.getRetakeRegistrationId());
    }

    private OutputGuarantee owned(Integer id, Integer rootId, Integer branchId) {
        OutputGuarantee g = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Guarantee not found: " + id));
        if (!rootId.equals(g.getRootTenantId()) || (branchId != null && !inBranch(g, branchId))) {
            throw new ResourceNotFoundException("Guarantee not found: " + id);
        }
        return g;
    }

    private boolean inBranch(OutputGuarantee g, Integer branchId) {
        return classRepository.findById(g.getClassId()).map(c -> branchId.equals(c.getPartnerId())).orElse(false);
    }

    private Integer rootOf(ClassEntity clazz) {
        return partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
    }

    private static Integer branchOf(ClassEntity clazz, Integer rootId) {
        return rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
