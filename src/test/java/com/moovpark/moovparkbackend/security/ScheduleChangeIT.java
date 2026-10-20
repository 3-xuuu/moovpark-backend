package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.UpdateScheduleRequest;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.MakeupRightRepository;
import com.moovpark.moovparkbackend.services.HolidayCalendarService;
import com.moovpark.moovparkbackend.services.ScheduleService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A6-02 / Q12: trung tâm huỷ buổi thì mặc định thêm buổi bù cả lớp vào cuối khoá (cùng thứ, giờ, bỏ ngày nghỉ); không xếp
 * được hoặc trung tâm chọn MAKEUP_RIGHT thì mới cấp quyền học bù cá nhân. Dời ngày được; không dời về quá khứ.
 */
class ScheduleChangeIT extends RoleAuditTestSupport {

    @Autowired ScheduleService scheduleService;
    @Autowired HolidayCalendarService holidays;
    @Autowired MakeupRightRepository rightRepository;
    @Autowired com.moovpark.moovparkbackend.services.AcademicPolicyService policies;

    private static final LocalDate FIRST_MONDAY = LocalDate.of(2031, 1, 1).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));

    private final class Setup {
        final Partner root = rootCenter("SC" + uid());
        final User owner = ownerUserOf(root);
        final Integer teacherId = teacherIdOf(teacherOf(root));
        final ClassEntity clazz;
        final Student student;
        final List<ClassSchedule> weeks;

        Setup() {
            clazz = classOf(root);
            clazz.setTeacherId(teacherId);
            classRepository.save(clazz);
            student = studentOf(root, null);
            enrollStudent(student, clazz);
            weeks = List.of(week(0), week(1), week(2));
        }

        ClassSchedule week(int n) {
            ClassSchedule cs = scheduleOf(clazz, teacherId, root.getId());
            cs.setDate(FIRST_MONDAY.plusWeeks(n));
            cs.setStartTime(LocalTime.of(18, 0));
            cs.setEndTime(LocalTime.of(19, 0));
            return classScheduleRepository.save(cs);
        }

        void cancel(ClassSchedule cs) {
            scheduleService.updateSchedule(cs.getId(), new UpdateScheduleRequest(null, null, null, "CANCELLED", null));
        }

        List<ClassSchedule> active() {
            return classScheduleRepository.findByClassId(clazz.getId()).stream()
                    .filter(c -> c.getStatus() != ScheduleStatus.CANCELLED)
                    .sorted(java.util.Comparator.comparing(ClassSchedule::getDate)).toList();
        }
    }

    @Test
    @DisplayName("A6-02: huỷ buổi → thêm buổi bù cả lớp vào tuần sau buổi cuối, cùng thứ và giờ; không cấp quyền học bù cá nhân")
    void cancellingAddsAClassMakeupSession() {
        Setup s = new Setup();

        s.cancel(s.weeks.get(1));

        List<ClassSchedule> active = s.active();
        assertThat(active).hasSize(3); // 3 buổi - 1 huỷ + 1 bù
        ClassSchedule makeup = active.get(2);
        assertThat(makeup.getDate()).isEqualTo(FIRST_MONDAY.plusWeeks(3));
        assertThat(makeup.getStartTime()).isEqualTo(LocalTime.of(18, 0));
        assertThat(makeup.getEndTime()).isEqualTo(LocalTime.of(19, 0));
        assertThat(rightRepository.findByStudentIdOrderByExpiresOnAscIdAsc(s.student.getId())).isEmpty();
    }

    @Test
    @DisplayName("A6-02: buổi bù cả lớp bỏ qua ngày nghỉ của trung tâm")
    void classMakeupSkipsHolidays() {
        Setup s = new Setup();
        holidays.add(s.root.getId(), FIRST_MONDAY.plusWeeks(3), "Tết", s.owner.getId());

        s.cancel(s.weeks.get(0));

        assertThat(s.active().get(2).getDate()).isEqualTo(FIRST_MONDAY.plusWeeks(4));
    }

    @Test
    @DisplayName("A6-02: lớp có ngày kết thúc sớm hơn buổi bù thì ngày kết thúc được dời theo")
    void classEndDateMovesWithTheMakeupSession() {
        Setup s = new Setup();
        s.clazz.setEndDate(FIRST_MONDAY.plusWeeks(2));
        classRepository.save(s.clazz);

        s.cancel(s.weeks.get(2));

        assertThat(classRepository.findById(s.clazz.getId()).orElseThrow().getEndDate())
                .isEqualTo(FIRST_MONDAY.plusWeeks(3));
    }

    @Test
    @DisplayName("Q12: chính sách makeup.centerCancelRule = MAKEUP_RIGHT giữ cách cũ — mỗi học viên một quyền học bù, không thêm buổi")
    void individualRightsRuleKeepsTheOldBehaviour() throws Exception {
        Setup s = new Setup();
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var draft = policies.create(s.root.getId(), null, new com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest(
                com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope.ROOT, s.root.getId(), null,
                mapper.readTree("{\"makeup\":{\"enabled\":true,\"centerCancelRule\":\"MAKEUP_RIGHT\"}}")));
        policies.publish(s.root.getId(), null, draft.id());

        s.cancel(s.weeks.get(1));

        assertThat(s.active()).hasSize(2);
        assertThat(rightRepository.findByStudentIdOrderByExpiresOnAscIdAsc(s.student.getId())).hasSize(1);
    }

    @Test
    @DisplayName("A6-02: dời buổi sang ngày khác được; dời về quá khứ hoặc buổi đã huỷ bị từ chối")
    void rescheduleChangesTheDateButNotIntoThePast() {
        Setup s = new Setup();
        ClassSchedule target = s.weeks.get(0);

        scheduleService.updateSchedule(target.getId(),
                new UpdateScheduleRequest(null, null, null, null, null, FIRST_MONDAY.plusDays(2)));
        assertThat(classScheduleRepository.findById(target.getId()).orElseThrow().getDate())
                .isEqualTo(FIRST_MONDAY.plusDays(2));

        assertThatThrownBy(() -> scheduleService.updateSchedule(target.getId(),
                new UpdateScheduleRequest(null, null, null, null, null, LocalDate.of(2020, 1, 6))))
                .isInstanceOf(IllegalStateException.class);

        s.cancel(s.weeks.get(1));
        assertThatThrownBy(() -> scheduleService.updateSchedule(s.weeks.get(1).getId(),
                new UpdateScheduleRequest(null, null, null, null, null, FIRST_MONDAY.plusWeeks(5))))
                .isInstanceOf(IllegalStateException.class);
    }
}
