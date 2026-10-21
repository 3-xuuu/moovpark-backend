package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.assessment.FrameworkDefinition;
import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.GraderInfo;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PeriodStatus;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Giáo viên môn của một lớp trong một kỳ (Q9, V77). Môn = mục cấp 1 của khung đã chốt cho lớp trong kỳ; môn không gán thuộc
 * giáo viên chủ nhiệm. Chỉ nhân sự trung tâm mẹ (chủ + học vụ) gán, nên controller kiểm quyền trước khi gọi vào đây.
 */
@Service
@RequiredArgsConstructor
public class ClassGraderService {

    public record Assignment(String itemCode, Integer teacherId) {}

    private final ClassPeriodGraderRepository graderRepository;
    private final ClassPeriodRepository classPeriodRepository;
    private final AcademicPeriodRepository periodRepository;
    private final ClassRepository classRepository;
    private final TeacherRepository teacherRepository;
    private final PartnerRepository partnerRepository;
    private final AssessmentFrameworkService frameworkService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<GraderInfo> list(Integer rootTenantId, Integer periodId, Integer classId) {
        classPeriodOf(rootTenantId, periodId, classId);
        List<ClassPeriodGrader> graders = graderRepository.findByClassIdAndPeriodId(classId, periodId);
        Map<Integer, Teacher> teachers = teachersById(graders);
        return graders.stream().sorted(Comparator.comparing(ClassPeriodGrader::getItemCode))
                .map(g -> new GraderInfo(g.getItemCode(), g.getTeacherId(), nameOf(teachers.get(g.getTeacherId())))).toList();
    }

    /** Thay toàn bộ phân công của lớp trong kỳ. Khoá kỳ thì không đổi; đang chấm vẫn đổi được (giáo viên môn nghỉ đột xuất). */
    @Transactional
    public List<GraderInfo> replace(Integer rootTenantId, Integer periodId, Integer classId, List<Assignment> assignments,
                                    Integer assignedByUserId) {
        ClassPeriod classPeriod = classPeriodOf(rootTenantId, periodId, classId);
        AcademicPeriod period = periodRepository.findByIdAndRootTenantId(periodId, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Academic period not found: " + periodId));
        if (period.getStatus() == PeriodStatus.LOCKED) {
            throw new IllegalStateException("The period is locked, so subject teachers can no longer change.");
        }
        if (classPeriod.getFrameworkId() == null) {
            throw new BusinessException("NO_FRAMEWORK", "Pick an assessment framework for the class before assigning subject teachers.");
        }
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        if (clazz.getTeacherId() == null && !assignments.isEmpty()) {
            throw new BusinessException("NO_HOMEROOM_TEACHER", "Set the homeroom teacher of the class before assigning subject teachers.");
        }
        Set<String> tops = frameworkService.usableDefinition(rootTenantId, classPeriod.getFrameworkId()).items().stream()
                .map(FrameworkDefinition.Item::code).collect(Collectors.toSet());
        Map<String, Integer> wanted = new LinkedHashMap<>();
        for (Assignment a : assignments) {
            if (a.itemCode() == null || !tops.contains(a.itemCode())) {
                throw new BusinessException("SUBJECT_UNKNOWN", "Not a subject of the framework: " + a.itemCode());
            }
            if (a.teacherId() == null) continue;   // không chọn giáo viên = để giáo viên chủ nhiệm chấm
            if (wanted.put(a.itemCode(), a.teacherId()) != null) {
                throw new BusinessException("SUBJECT_DUPLICATE", "A subject can only have one teacher: " + a.itemCode());
            }
        }
        Map<Integer, Teacher> teachers = new HashMap<>();
        for (Integer teacherId : new HashSet<>(wanted.values())) {
            Teacher t = teacherRepository.findById(teacherId)
                    .orElseThrow(() -> new ResourceNotFoundException("Teacher not found: " + teacherId));
            if (!rootTenantId.equals(t.getRootTenantId())) throw new ResourceNotFoundException("Teacher not found: " + teacherId);
            teachers.put(teacherId, t);
        }

        Map<String, Integer> before = graderRepository.findByClassIdAndPeriodId(classId, periodId).stream()
                .collect(Collectors.toMap(ClassPeriodGrader::getItemCode, ClassPeriodGrader::getTeacherId));
        graderRepository.deleteByClassIdAndPeriodId(classId, periodId);
        graderRepository.flush();
        List<ClassPeriodGrader> saved = new ArrayList<>();
        for (Map.Entry<String, Integer> e : wanted.entrySet()) {
            saved.add(ClassPeriodGrader.builder().classId(classId).periodId(periodId).itemCode(e.getKey())
                    .teacherId(e.getValue()).assignedByUserId(assignedByUserId).build());
        }
        graderRepository.saveAll(saved);

        // Báo giáo viên mới được giao (không báo lại người đã giữ đúng môn đó).
        for (Map.Entry<String, Integer> e : wanted.entrySet()) {
            if (e.getValue().equals(before.get(e.getKey()))) continue;
            Teacher t = teachers.get(e.getValue());
            if (t.getUserId() == null) continue;
            notificationService.notifyTeacherUser(rootTenantId, t.getUserId(),
                    StaffNotice.REPORT_PART_ASSIGNED.title(langOf(rootTenantId)),
                    clazz.getClassName() + " — " + e.getKey(), "/reports/grid");
        }
        return list(rootTenantId, periodId, classId);
    }

    /** Khung của lớp trong kỳ đổi thì phân công theo khung cũ hết nghĩa. */
    @Transactional
    public void clear(Integer classId, Integer periodId) {
        graderRepository.deleteByClassIdAndPeriodId(classId, periodId);
    }

    /**
     * Kỳ sang GRADING: lớp chưa có phân công thì kế thừa từ kỳ gần nhất trước đó của cùng lớp dùng cùng dòng khung (cùng
     * {@code lineage_id}); chỉ chép môn còn tồn tại trong khung mới. Giáo viên môn vẫn tương tự kỳ trước, đỡ gán lại mỗi kỳ.
     */
    @Transactional
    public void carryOver(AcademicPeriod period, Integer rootTenantId) {
        for (ClassPeriod cp : classPeriodRepository.findByPeriodId(period.getId())) {
            if (cp.getFrameworkId() == null) continue;
            if (!graderRepository.findByClassIdAndPeriodId(cp.getClassId(), period.getId()).isEmpty()) continue;
            Optional<ClassPeriod> previous = previousWithGraders(cp, period, rootTenantId);
            if (previous.isEmpty()) continue;
            Set<String> tops = frameworkService.usableDefinition(rootTenantId, cp.getFrameworkId()).items().stream()
                    .map(FrameworkDefinition.Item::code).collect(Collectors.toSet());
            ClassEntity clazz = classRepository.findById(cp.getClassId()).orElse(null);
            if (clazz == null || clazz.getTeacherId() == null) continue;
            List<ClassPeriodGrader> copy = graderRepository
                    .findByClassIdAndPeriodId(cp.getClassId(), previous.get().getPeriodId()).stream()
                    .filter(g -> tops.contains(g.getItemCode()))
                    .map(g -> (ClassPeriodGrader) ClassPeriodGrader.builder().classId(cp.getClassId()).periodId(period.getId())
                            .itemCode(g.getItemCode()).teacherId(g.getTeacherId()).build())
                    .collect(Collectors.toList());
            graderRepository.saveAll(copy);
        }
    }

    private Optional<ClassPeriod> previousWithGraders(ClassPeriod current, AcademicPeriod period, Integer rootTenantId) {
        UUID lineage = frameworkService.lineageOf(rootTenantId, current.getFrameworkId());
        ClassPeriod best = null;
        AcademicPeriod bestPeriod = null;
        for (ClassPeriod other : classPeriodRepository.findByClassId(current.getClassId())) {
            if (other.getPeriodId().equals(period.getId()) || other.getFrameworkId() == null) continue;
            AcademicPeriod p = periodRepository.findById(other.getPeriodId()).orElse(null);
            if (p == null || p.getEndDate() == null || period.getStartDate() == null || !p.getEndDate().isBefore(period.getStartDate())) continue;
            if (!lineage.equals(frameworkService.lineageOf(rootTenantId, other.getFrameworkId()))) continue;
            if (graderRepository.findByClassIdAndPeriodId(other.getClassId(), other.getPeriodId()).isEmpty()) continue;
            if (bestPeriod == null || p.getEndDate().isAfter(bestPeriod.getEndDate())) {
                best = other;
                bestPeriod = p;
            }
        }
        return Optional.ofNullable(best);
    }

    private ClassPeriod classPeriodOf(Integer rootTenantId, Integer periodId, Integer classId) {
        periodRepository.findByIdAndRootTenantId(periodId, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Academic period not found: " + periodId));
        return classPeriodRepository.findByClassIdAndPeriodId(classId, periodId)
                .orElseThrow(() -> new BusinessException("This class does not belong to the period."));
    }

    private Map<Integer, Teacher> teachersById(List<ClassPeriodGrader> graders) {
        return teacherRepository.findAllById(graders.stream().map(ClassPeriodGrader::getTeacherId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Teacher::getId, t -> t));
    }

    private static String nameOf(Teacher t) {
        return t == null ? null : t.getFullName();
    }

    private String langOf(Integer rootTenantId) {
        return partnerRepository.findById(rootTenantId).map(Partner::getSourceLang)
                .filter(l -> l != null && !l.isBlank()).orElse("en");
    }
}
