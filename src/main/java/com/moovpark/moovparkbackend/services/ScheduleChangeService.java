package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.ClassScheduleLesson;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleLessonRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Thay đổi buổi học do trung tâm (A6-02/Q12, C6): huỷ buổi, dời ngày/giờ, đổi giáo viên.
 *
 * <p>WHY: trước đây huỷ một buổi chỉ có một cách bù — mỗi học viên một quyền học bù ở lớp KHÁC cùng khoá — nên khoá chỉ có
 * một lớp thì 12 quyền không dùng được; đổi giờ hay đổi giáo viên không báo ai. Nay: chính sách {@code makeup.centerCancelRule}
 * (mặc định {@code RESCHEDULE_CLASS}) thêm một buổi bù cả lớp vào cuối khoá, cùng thứ và giờ với buổi bị huỷ, bỏ ngày nghỉ;
 * chỉ khi không xếp được (hoặc trung tâm chọn {@code MAKEUP_RIGHT}) mới cấp quyền học bù cá nhân. Mọi thay đổi đều báo phụ huynh
 * của lớp và giáo viên theo ngôn ngữ trung tâm.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ScheduleChangeService {

    public static final String RULE_RESCHEDULE_CLASS = "RESCHEDULE_CLASS";
    /** Bù cuối khoá tối đa ngần này tuần sau buổi cuối của lớp. */
    private static final int MAX_WEEKS_AHEAD = 12;

    private final ClassScheduleRepository scheduleRepository;
    private final ClassScheduleLessonRepository scheduleLessonRepository;
    private final ClassRepository classRepository;
    private final PartnerRepository partnerRepository;
    private final StudentClassRepository studentClassRepository;
    private final TeacherRepository teacherRepository;
    private final AcademicPolicyService academicPolicies;
    private final HolidayCalendarService holidayCalendar;
    private final MakeupService makeupService;
    private final EnrollmentNotifier notifier;
    private final TalentWalletService talentWalletService;
    private final NotificationService notificationService;

    /** Giá trị của buổi trước khi sửa, để so sánh và thông báo. */
    public record Before(LocalDate date, LocalTime start, LocalTime end, Integer teacherId) {
        public static Before of(ClassSchedule s) {
            return new Before(s.getDate(), s.getStartTime(), s.getEndTime(), s.getTeacherId());
        }
    }

    /**
     * Buổi vừa bị trung tâm huỷ. Thêm buổi bù cả lớp nếu chính sách cho và xếp được; ngược lại cấp quyền học bù cá nhân.
     *
     * @return buổi bù cả lớp, rỗng nếu dùng quyền học bù cá nhân
     */
    @Transactional
    public Optional<ClassSchedule> onCancelled(ClassSchedule cancelled) {
        // Buổi đã bị tính phí Talent rồi mới huỷ: trả phí về ví (không có phí thì không làm gì). Không hoàn ra tiền mặt.
        talentWalletService.reverseFee(cancelled.getId());
        ClassEntity clazz = classRepository.findById(cancelled.getClassId()).orElse(null);
        if (clazz == null) return Optional.empty();
        Integer rootId = rootOf(clazz);
        Integer branchId = rootId != null && !rootId.equals(clazz.getPartnerId()) ? clazz.getPartnerId() : null;
        String rule = academicPolicies.textValue(rootId, branchId, clazz.getCourseId(), RULE_RESCHEDULE_CLASS,
                "makeup", "centerCancelRule");
        Optional<ClassSchedule> replacement = RULE_RESCHEDULE_CLASS.equals(rule)
                ? addClassMakeupSession(cancelled, clazz, rootId) : Optional.empty();
        if (replacement.isEmpty()) {
            makeupService.grantForCancelledSchedule(cancelled);
        }
        notifyCancelled(cancelled, clazz, rootId, replacement.orElse(null));
        return replacement;
    }

    /** Buổi vừa đổi ngày, giờ hoặc giáo viên (không phải huỷ): báo phụ huynh khi ngày/giờ đổi, báo giáo viên liên quan. */
    @Transactional
    public void onChanged(ClassSchedule saved, Before before) {
        ClassEntity clazz = classRepository.findById(saved.getClassId()).orElse(null);
        if (clazz == null) return;
        Integer rootId = rootOf(clazz);
        if (rootId == null) return;
        boolean timeChanged = !java.util.Objects.equals(before.date(), saved.getDate())
                || !java.util.Objects.equals(before.start(), saved.getStartTime())
                || !java.util.Objects.equals(before.end(), saved.getEndTime());
        boolean teacherChanged = !java.util.Objects.equals(before.teacherId(), saved.getTeacherId());
        if (timeChanged) {
            for (Integer studentId : activeStudentIds(clazz.getId())) {
                notifier.toParentOf(studentId, rootId, ParentNotificationI18n.Key.SCHEDULE_CHANGED_TITLE,
                        ParentNotificationI18n.Key.SCHEDULE_CHANGED_BODY, clazz.getClassName(), before.date(),
                        saved.getDate(), saved.getStartTime(), saved.getEndTime());
            }
            notifyTeacher(saved.getTeacherId(), rootId, ParentNotificationI18n.Key.SCHEDULE_CHANGED_TITLE,
                    ParentNotificationI18n.Key.SCHEDULE_CHANGED_BODY, clazz.getClassName(), before.date(),
                    saved.getDate(), saved.getStartTime(), saved.getEndTime());
        }
        if (teacherChanged) {
            talentWalletService.reverseFeeIfTeacherChanged(saved.getId(), saved.getTeacherId());
            notifyTeacher(saved.getTeacherId(), rootId, ParentNotificationI18n.Key.SCHEDULE_CHANGED_TITLE,
                    ParentNotificationI18n.Key.SCHEDULE_TEACHER_ASSIGNED_BODY, clazz.getClassName(), saved.getDate(),
                    saved.getStartTime());
            notifyTeacher(before.teacherId(), rootId, ParentNotificationI18n.Key.SCHEDULE_CHANGED_TITLE,
                    ParentNotificationI18n.Key.SCHEDULE_TEACHER_REMOVED_BODY, clazz.getClassName(), saved.getDate(),
                    saved.getStartTime());
        }
    }

    // ───────────────────────────── buổi bù cả lớp ─────────────────────────────

    private Optional<ClassSchedule> addClassMakeupSession(ClassSchedule cancelled, ClassEntity clazz, Integer rootId) {
        if (cancelled.getDate() == null || cancelled.getStartTime() == null || cancelled.getEndTime() == null) {
            return Optional.empty();
        }
        LocalDate last = scheduleRepository.findByClassId(clazz.getId()).stream()
                .filter(s -> s.getStatus() != ScheduleStatus.CANCELLED && s.getDate() != null)
                .map(ClassSchedule::getDate).max(LocalDate::compareTo).orElse(cancelled.getDate());
        if (last.isBefore(cancelled.getDate())) last = cancelled.getDate();

        LocalDate candidate = last.plusDays(1);
        while (candidate.getDayOfWeek() != cancelled.getDate().getDayOfWeek()) candidate = candidate.plusDays(1);
        LocalDate limit = last.plusWeeks(MAX_WEEKS_AHEAD);
        Set<LocalDate> holidays = holidayCalendar.datesBetween(rootId, candidate, limit);

        for (; !candidate.isAfter(limit); candidate = candidate.plusWeeks(1)) {
            if (holidays.contains(candidate)) continue;
            if (scheduleRepository.existsConflict(cancelled.getTeacherId(), clazz.getId(), candidate,
                    cancelled.getStartTime(), cancelled.getEndTime(), ScheduleStatus.SCHEDULED)) {
                continue;
            }
            ClassSchedule added = scheduleRepository.save(ClassSchedule.builder()
                    .teacherId(cancelled.getTeacherId())
                    .classId(cancelled.getClassId())
                    .courseId(cancelled.getCourseId())
                    .partnerId(cancelled.getPartnerId())
                    .date(candidate)
                    .startTime(cancelled.getStartTime())
                    .endTime(cancelled.getEndTime())
                    .status(ScheduleStatus.SCHEDULED)
                    .build());
            // Buổi bù dạy lại đúng bài của buổi bị huỷ.
            List<ClassScheduleLesson> lessons = scheduleLessonRepository.findByClassScheduleId(cancelled.getId());
            if (!lessons.isEmpty()) {
                scheduleLessonRepository.saveAll(lessons.stream()
                        .map(l -> ClassScheduleLesson.builder().classScheduleId(added.getId()).lessonId(l.getLessonId()).build())
                        .toList());
            }
            // Lớp kết thúc trước buổi bù thì dời ngày kết thúc, nếu không job kết khoá đóng lớp trước khi buổi này diễn ra.
            if (clazz.getEndDate() != null && clazz.getEndDate().isBefore(candidate)) {
                clazz.setEndDate(candidate);
                classRepository.save(clazz);
            }
            log.info("Class makeup session {} added on {} for cancelled session {} of class {}",
                    added.getId(), candidate, cancelled.getId(), clazz.getId());
            return Optional.of(added);
        }
        log.info("No slot for a class makeup session of cancelled session {}; falling back to individual makeup rights",
                cancelled.getId());
        return Optional.empty();
    }

    // ───────────────────────────── thông báo ─────────────────────────────

    private void notifyCancelled(ClassSchedule cancelled, ClassEntity clazz, Integer rootId, ClassSchedule replacement) {
        if (rootId == null) return;
        for (Integer studentId : activeStudentIds(clazz.getId())) {
            if (replacement != null) {
                notifier.toParentOf(studentId, rootId, ParentNotificationI18n.Key.SCHEDULE_CANCELLED_TITLE,
                        ParentNotificationI18n.Key.SCHEDULE_CANCELLED_MAKEUP_BODY, clazz.getClassName(),
                        cancelled.getDate(), replacement.getDate(), replacement.getStartTime());
            } else {
                notifier.toParentOf(studentId, rootId, ParentNotificationI18n.Key.SCHEDULE_CANCELLED_TITLE,
                        ParentNotificationI18n.Key.SCHEDULE_CANCELLED_BODY, clazz.getClassName(), cancelled.getDate());
            }
        }
        notifyTeacher(cancelled.getTeacherId(), rootId, ParentNotificationI18n.Key.SCHEDULE_CANCELLED_TITLE,
                ParentNotificationI18n.Key.SCHEDULE_CANCELLED_BODY, clazz.getClassName(), cancelled.getDate());
    }

    private List<Integer> activeStudentIds(Integer classId) {
        return studentClassRepository.findByClassId(classId).stream()
                .filter(sc -> sc.getStatus() == EnrollmentStatus.ACTIVE)
                .map(StudentClass::getStudentId).toList();
    }

    private void notifyTeacher(Integer teacherId, Integer rootId, ParentNotificationI18n.Key titleKey,
                               ParentNotificationI18n.Key bodyKey, Object... args) {
        if (teacherId == null) return;
        try {
            var teacher = teacherRepository.findById(teacherId).orElse(null);
            if (teacher == null || teacher.getUserId() == null) return;
            String lang = notifier.languageOf(rootId);
            notificationService.notifyTeacherUser(rootId, teacher.getUserId(),
                    ParentNotificationI18n.t(lang, titleKey), ParentNotificationI18n.t(lang, bodyKey, args), null);
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo lịch cho giáo viên {}: {}", teacherId, ex.getMessage());
        }
    }

    private Integer rootOf(ClassEntity clazz) {
        return partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
    }
}
