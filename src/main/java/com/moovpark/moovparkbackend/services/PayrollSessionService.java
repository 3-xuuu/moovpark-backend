package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PayrollSessionConfirmation;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PayrollSessionConfirmationRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Buổi dạy đủ điều kiện trả lương theo buổi (A10-01/Q16).
 *
 * <p>WHY: lương theo buổi từng đếm mọi buổi chưa huỷ của {@code schedule.teacherId} trong cả tháng — kể cả buổi chưa diễn ra, buổi
 * giáo viên không có mặt, và buổi dạy thay (người dạy thật không được trả, người được xếp lịch vẫn được trả). Nay mặc định
 * ({@code payroll.sessionBasis = CHECK_IN}) chỉ trả buổi ĐÃ KẾT THÚC mà giáo viên được xếp lịch đã check-in. Ngoại lệ (quên
 * check-in, dạy thay) do học vụ xác nhận trong {@link PayrollSessionConfirmation}, kèm lý do; buổi đã xác nhận trả cho
 * {@code paidTeacherId}. Cơ sở khác: {@code ATTENDANCE} (có điểm danh của buổi), {@code SCHEDULE} (như cũ: theo lịch).</p>
 */
@Service
@RequiredArgsConstructor
public class PayrollSessionService {

    public static final String BASIS_CHECK_IN = "CHECK_IN";
    public static final String BASIS_ATTENDANCE = "ATTENDANCE";
    public static final String BASIS_SCHEDULE = "SCHEDULE";

    private final PayrollSessionConfirmationRepository repository;
    private final ClassScheduleRepository scheduleRepository;
    private final ClassRepository classRepository;
    private final PartnerRepository partnerRepository;
    private final TeacherRepository teacherRepository;
    private final AcademicPolicyService academicPolicies;
    private final TenantClock clock;

    /** Một buổi chờ xác nhận. */
    public record PendingSession(Integer scheduleId, Integer classId, String className, LocalDate date, LocalTime startTime,
                                 LocalTime endTime, Integer teacherId, String teacherName) {}

    /** Cơ sở tính buổi của trung tâm gốc. */
    @Transactional(readOnly = true)
    public String basisOf(Integer rootId) {
        String basis = academicPolicies.textValue(rootId, null, null, BASIS_CHECK_IN, "payroll", "sessionBasis");
        return List.of(BASIS_CHECK_IN, BASIS_ATTENDANCE, BASIS_SCHEDULE).contains(basis) ? basis : BASIS_CHECK_IN;
    }

    /**
     * Số buổi được trả của từng giáo viên trong khoảng, ở các node {@code coveredNodeIds}. Giờ "hiện tại" tính theo giờ của
     * {@code clockNodeId} (đơn vị trả lương).
     *
     * @return teacherId → số buổi; giáo viên không có buổi thì không có khoá
     */
    @Transactional(readOnly = true)
    public Map<Integer, Long> paidSessions(Integer rootId, Integer clockNodeId, Collection<Integer> teacherIds,
                                           Collection<Integer> coveredNodeIds, LocalDate from, LocalDate to) {
        Map<Integer, Long> result = new HashMap<>();
        if (teacherIds.isEmpty() || coveredNodeIds.isEmpty()) return result;
        String basis = basisOf(rootId);
        if (BASIS_SCHEDULE.equals(basis)) {
            for (Object[] row : scheduleRepository.countTaughtSessionsGroupedByTeacher(teacherIds, coveredNodeIds, from, to)) {
                result.put((Integer) row[0], ((Number) row[1]).longValue());
            }
            return result;
        }
        LocalDateTime now = clock.now(clockNodeId);
        List<Object[]> own = BASIS_ATTENDANCE.equals(basis)
                ? repository.countAttendedByTeacher(teacherIds, coveredNodeIds, from, to, now.toLocalDate(), now.toLocalTime())
                : repository.countCheckedInByTeacher(teacherIds, coveredNodeIds, from, to, now.toLocalDate(), now.toLocalTime());
        for (Object[] row : own) result.merge((Integer) row[0], ((Number) row[1]).longValue(), Long::sum);
        for (Object[] row : repository.countConfirmedByPaidTeacher(teacherIds, coveredNodeIds, from, to)) {
            result.merge((Integer) row[0], ((Number) row[1]).longValue(), Long::sum);
        }
        return result;
    }

    /** Buổi chờ xác nhận của một tháng trong phạm vi của người gọi ({@code branchId} null = cả chuỗi). */
    @Transactional(readOnly = true)
    public List<PendingSession> pending(Integer rootId, Integer branchId, YearMonth month) {
        List<Integer> nodes = nodesOf(rootId, branchId);
        LocalDateTime now = clock.now(branchId != null ? branchId : rootId);
        List<PendingSession> out = new ArrayList<>();
        for (ClassSchedule s : repository.findPending(nodes, month.atDay(1), month.atEndOfMonth(),
                now.toLocalDate(), now.toLocalTime())) {
            String className = classRepository.findById(s.getClassId()).map(ClassEntity::getClassName).orElse(null);
            String teacherName = teacherRepository.findById(s.getTeacherId()).map(Teacher::getFullName).orElse(null);
            out.add(new PendingSession(s.getId(), s.getClassId(), className, s.getDate(), s.getStartTime(), s.getEndTime(),
                    s.getTeacherId(), teacherName));
        }
        return out;
    }

    /**
     * Học vụ xác nhận một buổi đã kết thúc để trả lương.
     *
     * @param paidTeacherId người được trả; null = giáo viên được xếp lịch (quên check-in). Khác giáo viên của lịch = dạy thay.
     */
    @Transactional
    public PayrollSessionConfirmation confirm(Integer rootId, Integer branchId, Integer scheduleId, Integer paidTeacherId,
                                              String reason, Integer userId) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("PAYROLL_SESSION_REASON_REQUIRED", "A reason is required to confirm a session for payroll.");
        }
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        ClassEntity clazz = classRepository.findById(schedule.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        Integer classRoot = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (!rootId.equals(classRoot) || (branchId != null && !branchId.equals(clazz.getPartnerId()))) {
            throw new ForbiddenException("This session is outside your center.");
        }
        if (schedule.getStatus() == ScheduleStatus.CANCELLED) {
            throw new BusinessException("PAYROLL_SESSION_CANCELLED", "A cancelled session cannot be paid.");
        }
        LocalDateTime now = clock.now(clazz.getPartnerId());
        LocalDateTime end = LocalDateTime.of(schedule.getDate(), schedule.getEndTime() == null ? LocalTime.MAX : schedule.getEndTime());
        if (end.isAfter(now)) {
            throw new BusinessException("PAYROLL_SESSION_NOT_ENDED", "The session has not ended yet.");
        }
        Integer paid = paidTeacherId != null ? paidTeacherId : schedule.getTeacherId();
        if (paid == null) {
            throw new BusinessException("PAYROLL_SESSION_NO_TEACHER", "Choose the teacher who taught this session.");
        }
        Teacher teacher = teacherRepository.findById(paid).orElseThrow(() -> new ResourceNotFoundException("Teacher not found."));
        if (!rootId.equals(teacher.getRootTenantId())) {
            throw new ForbiddenException("This teacher does not belong to your center.");
        }
        PayrollSessionConfirmation confirmation = repository.findByClassScheduleId(scheduleId)
                .orElseGet(() -> PayrollSessionConfirmation.builder().classScheduleId(scheduleId).build());
        confirmation.setPaidTeacherId(paid);
        String trimmed = reason.trim();
        confirmation.setReason(trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed);
        confirmation.setConfirmedByUserId(userId);
        return repository.save(confirmation);
    }

    private List<Integer> nodesOf(Integer rootId, Integer branchId) {
        if (branchId != null) return List.of(branchId);
        List<Integer> nodes = new ArrayList<>(partnerRepository.findIdsByParentId(rootId));
        nodes.add(rootId);
        return nodes;
    }

    /** Dùng cho test và báo cáo: tập node của một trung tâm gốc. */
    public Set<Integer> treeNodes(Integer rootId) {
        return Set.copyOf(nodesOf(rootId, null));
    }
}
