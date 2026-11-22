package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.CreateWeeklyScheduleRequest;
import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.CreateWeeklyScheduleRequest.WeeklyItem;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.HolidayCalendarService;
import com.moovpark.moovparkbackend.services.ScheduleService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * A6-01 / A6-05 (migration V88): bộ tạo lịch theo tuần bỏ ngày nghỉ của trung tâm và, khi được yêu cầu, kéo dài tới đủ số buổi
 * đã bán của lớp.
 */
class ScheduleHolidayIT extends RoleAuditTestSupport {

    @Autowired ScheduleService scheduleService;
    @Autowired HolidayCalendarService holidays;
    @Autowired com.moovpark.moovparkbackend.repositories.AcademicProgramRepository programRepository;
    @Autowired com.moovpark.moovparkbackend.repositories.CourseRepository courseRepository;

    /** Thứ Hai đầu tiên của năm 2030 — xa hiện tại để không đụng buổi mẫu của các test khác. */
    private static final LocalDate FIRST_MONDAY = LocalDate.of(2030, 1, 1).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));

    private final class Setup {
        final Partner root = rootCenter("HOL" + uid());
        final User owner = ownerUserOf(root);
        final User teacher = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacher);
        final ClassEntity clazz;

        Setup(int sessions) {
            clazz = classOf(root);
            clazz.setTeacherId(teacherId);
            clazz.setNumberOfSessions(sessions);
            classRepository.save(clazz);
        }

        List<LocalDate> generate(LocalDate from, LocalDate to, Boolean untilComplete) {
            var item = new WeeklyItem(clazz.getId(), null, teacherId, DayOfWeek.MONDAY,
                    LocalTime.of(18, 0), LocalTime.of(19, 0), null);
            scheduleService.createWeeklySchedule(new CreateWeeklyScheduleRequest(
                    root.getId(), from, to, List.of(item), untilComplete));
            return datesOf();
        }

        List<LocalDate> datesOf() {
            return classScheduleRepository.findByClassId(clazz.getId()).stream()
                    .filter(s -> s.getStatus() != ScheduleStatus.CANCELLED)
                    .map(ClassSchedule::getDate).sorted().toList();
        }
    }

    @Test
    @DisplayName("A6-01: bộ tạo lịch bỏ qua ngày nghỉ của trung tâm")
    void generatorSkipsHolidays() {
        Setup s = new Setup(10);
        LocalDate holiday = FIRST_MONDAY.plusWeeks(2);
        holidays.add(s.root.getId(), holiday, "Tết", s.owner.getId());

        List<LocalDate> dates = s.generate(FIRST_MONDAY, FIRST_MONDAY.plusWeeks(4), null);

        assertThat(dates).hasSize(4).doesNotContain(holiday);
        assertThat(dates).contains(FIRST_MONDAY, FIRST_MONDAY.plusWeeks(1), FIRST_MONDAY.plusWeeks(3), FIRST_MONDAY.plusWeeks(4));
    }

    @Test
    @DisplayName("A6-05: untilSessionsComplete kéo dài qua toDate tới đủ số buổi đã bán, bỏ ngày nghỉ")
    void generatorRunsUntilTheClassHasAllItsSessions() {
        Setup s = new Setup(6);
        LocalDate holiday = FIRST_MONDAY.plusWeeks(2);
        holidays.add(s.root.getId(), holiday, "Tết", s.owner.getId());

        List<LocalDate> dates = s.generate(FIRST_MONDAY, FIRST_MONDAY.plusWeeks(1), true);

        assertThat(dates).hasSize(6).doesNotContain(holiday);
        assertThat(dates.get(5)).isEqualTo(FIRST_MONDAY.plusWeeks(6));
    }

    @Test
    @DisplayName("A6-05: buổi đã có (chưa huỷ) được tính vào số buổi đã bán")
    void existingSessionsCountTowardsTheTotal() {
        Setup s = new Setup(6);
        for (int i = 0; i < 2; i++) {
            ClassSchedule existing = scheduleOf(s.clazz, s.teacherId, s.root.getId());
            existing.setDate(LocalDate.of(2029, 12, 3).plusWeeks(i));
            existing.setStartTime(LocalTime.of(9, 0));
            existing.setEndTime(LocalTime.of(10, 0));
            classScheduleRepository.save(existing);
        }

        List<LocalDate> dates = s.generate(FIRST_MONDAY, FIRST_MONDAY, true);

        assertThat(dates).hasSize(6);
    }

    @Test
    @DisplayName("A6-05: không có untilSessionsComplete thì chỉ tạo trong khoảng ngày như cũ")
    void withoutTheFlagTheDateRangeStillRules() {
        Setup s = new Setup(6);

        List<LocalDate> dates = s.generate(FIRST_MONDAY, FIRST_MONDAY.plusWeeks(1), false);

        assertThat(dates).hasSize(2);
    }

    @Test
    @DisplayName("A6-01: chủ thêm ngày nghỉ qua API; lễ tân chỉ xem; trung tâm khác không thấy")
    void holidayApiRespectsRolesAndTenancy() throws Exception {
        Setup s = new Setup(6);
        User reception = staffOf(s.root, StaffRole.RECEPTION);
        User outsider = ownerUserOf(rootCenter("HOLout" + uid()));
        String body = "{\"date\":\"" + FIRST_MONDAY.plusWeeks(2) + "\",\"name\":\"Tết\"}";

        var ok = mockMvc.perform(post("/api/partner/holidays").header("Authorization", bearer(s.owner))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        var denied = mockMvc.perform(post("/api/partner/holidays").header("Authorization", bearer(reception))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        var readByReception = mockMvc.perform(get("/api/partner/holidays?year=2030")
                .header("Authorization", bearer(reception))).andReturn();
        var readByOutsider = mockMvc.perform(get("/api/partner/holidays?year=2030")
                .header("Authorization", bearer(outsider))).andReturn();

        assertThat(ok.getResponse().getStatus()).isEqualTo(201);
        assertThat(denied.getResponse().getStatus()).isEqualTo(403);
        assertThat(readByReception.getResponse().getContentAsString()).contains("Tết");
        assertThat(readByOutsider.getResponse().getContentAsString()).doesNotContain("Tết");
    }

    @Test
    @DisplayName("A6-01: áp gợi ý ngày nghỉ VN thêm ngày còn thiếu và không thêm lại lần hai")
    void applyingSuggestionsIsIdempotent() {
        Setup s = new Setup(6);

        int first = holidays.applySuggestions(s.root.getId(), "VN", 2026, s.owner.getId());
        int second = holidays.applySuggestions(s.root.getId(), "VN", 2026, s.owner.getId());

        assertThat(first).isGreaterThan(0);
        assertThat(second).isZero();
        assertThat(holidays.list(s.root.getId(), 2026)).hasSize(first);
    }

    @Test
    @DisplayName("TC-B-04: một buổi tạo đơn lẻ vào ngày lễ vẫn được tạo nhưng có cảnh báo")
    void singleSessionOnAHolidayWarnsButIsCreated() throws Exception {
        Setup s = new Setup(6);
        var program = programRepository.save(com.moovpark.moovparkbackend.models.AcademicProgram.builder()
                .partnerId(s.root.getId()).name("Program " + uid()).build());
        var course = courseRepository.save(com.moovpark.moovparkbackend.models.Course.builder()
                .partnerId(s.root.getId()).programId(program.getId()).title("Course " + uid()).level("L1").build());
        LocalDate holiday = FIRST_MONDAY.plusWeeks(3);
        holidays.add(s.root.getId(), holiday, "Tết", s.owner.getId());

        String onHoliday = mockMvc.perform(post("/api/schedules").header("Authorization", bearer(s.owner))
                .contentType(MediaType.APPLICATION_JSON).content(sessionJson(s, course.getId(), holiday)))
                .andReturn().getResponse().getContentAsString();
        String normalDay = mockMvc.perform(post("/api/schedules").header("Authorization", bearer(s.owner))
                .contentType(MediaType.APPLICATION_JSON).content(sessionJson(s, course.getId(), holiday.plusDays(1))))
                .andReturn().getResponse().getContentAsString();

        assertThat(onHoliday).contains("\"success\":true").contains("SESSION_ON_HOLIDAY").contains("\"holidayName\":\"Tết\"");
        assertThat(normalDay).contains("\"success\":true").doesNotContain("SESSION_ON_HOLIDAY");
        assertThat(s.datesOf()).contains(holiday, holiday.plusDays(1));
    }

    private String sessionJson(Setup s, Integer courseId, LocalDate date) {
        return "{\"classId\":" + s.clazz.getId() + ",\"courseId\":" + courseId + ",\"partnerId\":" + s.root.getId()
                + ",\"teacherId\":" + s.teacherId + ",\"date\":\"" + date + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}";
    }
}
