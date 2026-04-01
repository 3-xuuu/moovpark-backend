package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.KidsmoovResponses;
import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.services.ScheduleService;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.utils.ResolveDateRange;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * ScheduleService — dịch từ IScheduleService.cs.
 *
 * Business rules giữ nguyên 100% từ C#:
 *   1. HasConflictAsync → hasConflict(): kiểm tra xung đột lịch với DB
 *   2. CreateAsync → createSchedule(): tạo 1 lịch, throw nếu conflict
 *   3. CreateWeeklyAsync → createWeeklySchedule(): tạo lịch lặp theo tuần
 *      - Kiểm tra xung đột với DB (mỗi ngày)
 *      - Kiểm tra xung đột nội bộ batch (createdSchedules.Any())
 *   4. GetLessonsByCourseAsync → getLessonsByCourse()
 */
import com.moovpark.moovparkbackend.dto.request.CreateWeeklyScheduleRequest;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScheduleServiceImpl implements ScheduleService {

    private final ClassScheduleRepository scheduleRepository;
    private final ClassRepository classRepository;
    private final TeacherRepository teacherRepository;
    private final PartnerRepository partnerRepository;
    private final LessonRepository lessonRepository;

    @Override
    public boolean hasConflict(Integer teacherId, Integer classId,
                               LocalDate date, LocalTime startTime, LocalTime endTime) {
        return scheduleRepository.existsConflict(
                teacherId, classId, date, startTime, endTime, ScheduleStatus.SCHEDULED);
    }

    @Override
    @Transactional
    public ClassSchedule createSchedule(Integer teacherId, Integer classId,
                                        Integer partnerId, LocalDate date,
                                        LocalTime startTime, LocalTime endTime) {

        if (hasConflict(teacherId, classId, date, startTime, endTime)) {
            throw new IllegalStateException("Schedule conflict detected!");
        }

        ClassSchedule schedule = ClassSchedule.builder()
                .teacherId(teacherId)
                .classId(classId)
                .partnerId(partnerId)
                .date(date)
                .startTime(startTime)
                .endTime(endTime)
                .status(ScheduleStatus.SCHEDULED)
                .build();

        return scheduleRepository.save(schedule);
    }

    @Override
    @Transactional
    public List<ClassSchedule> createWeeklySchedule(com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.CreateWeeklyScheduleRequest request) {
        LocalDate from = request.fromDate();
        LocalDate to   = request.toDate();
        List<ClassSchedule> batch = new ArrayList<>();

        for (var item : request.items()) {
            DayOfWeek itemDay = item.dayOfWeek();

            for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
                if (date.getDayOfWeek() != itemDay) continue;

                final LocalDate currentDate = date;

                if (hasConflict(request.teacherId(), item.classId(),
                        currentDate, item.startTime(), item.endTime())) {
                    throw new IllegalStateException(
                            "Schedule conflict on %s from %s to %s"
                            .formatted(currentDate, item.startTime(), item.endTime()));
                }

                boolean internalConflict = batch.stream().anyMatch(s ->
                        s.getDate().equals(currentDate)
                        && (s.getTeacherId().equals(request.teacherId())
                            || s.getClassId().equals(item.classId()))
                        && item.startTime().isBefore(s.getEndTime())
                        && item.endTime().isAfter(s.getStartTime())
                );

                if (internalConflict) {
                    throw new IllegalStateException(
                            "Duplicate schedule in batch on %s from %s to %s"
                            .formatted(currentDate, item.startTime(), item.endTime()));
                }

                ClassSchedule schedule = ClassSchedule.builder()
                        .teacherId(request.teacherId())
                        .classId(item.classId())
                        .partnerId(request.partnerId())
                        .date(currentDate)
                        .startTime(item.startTime())
                        .endTime(item.endTime())
                        .status(ScheduleStatus.SCHEDULED)
                        .build();

                batch.add(schedule);
            }
        }

        return scheduleRepository.saveAll(batch);
    }

    /**
     * Lấy lessons theo courseId — tương đương GetLessonsByCourseAsync().
     */
    public List<Lesson> getLessonsByCourse(Integer courseId) {
        return lessonRepository.findByCourseId(courseId);
    }

    /**
     * Lấy lịch theo partnerId và khoảng ngày.
     */
    @Override
    public List<ClassSchedule> getSchedulesByPartner(Integer partnerId,
                                                      LocalDate from, LocalDate to) {
        return scheduleRepository.findByPartnerIdAndDateBetween(partnerId, from, to);
    }

    @Override
    public List<ClassSchedule> getSchedulesByClass(Integer classId) {
        return scheduleRepository.findByClassId(classId);
    }

    @Override
    public List<ClassSchedule> getSchedulesByTeacher(Integer teacherId, LocalDate from, LocalDate to) {
        // LINQ: ClassSchedules.Where(s => s.TeacherId == teacherId && s.Date >= from && s.Date <= to)
        // Need to add this to repository or use a custom query
        return scheduleRepository.findByTeacherIdAndDateBetween(teacherId, from, to);
    }

    @Override
    public List<KidsmoovResponses.ScheduleDto> getSchedulesByTeacherAndWeek(Integer teacherId, Integer partnerId, LocalDate weekStart, LocalDate weekEnd) {
        LocalDate[] dates = ResolveDateRange.resolveDateRange(weekStart, weekEnd);

        List<ClassSchedule> schedules = scheduleRepository.findByTeacherAndPartnerAndDateRange(
                teacherId, partnerId, dates[0], dates[1]);

        return schedules.stream().map(cs -> new KidsmoovResponses.ScheduleDto(
                cs.getId(), cs.getClassId(),
                cs.getClassEntity() != null ? cs.getClassEntity().getClassName() : "",
                cs.getTeacherId(),
                cs.getTeacher() != null ? cs.getTeacher().getFullName() : "",
                cs.getPartnerId(), cs.getDate(), cs.getStartTime(), cs.getEndTime(), cs.getStatus().name(),
                cs.getScheduleLessons().stream()
                        .map(sl -> new KidsmoovResponses.ScheduleLessonDto(sl.getId().getLessonId(), sl.getId().getClassScheduleId()))
                        .collect(Collectors.toList())
        )).collect(Collectors.toList());
    }

    @Override
    public List<KidsmoovResponses.ClassDetailDto> getClassesForTeacher(Integer teacherId, Integer partnerId, LocalDate weekStart, LocalDate weekEnd) {
        LocalDate[] dates = ResolveDateRange.resolveDateRange(weekStart, weekEnd);

        // 1. Lấy classIds từ ClassSchedules
        List<Integer> classIds = scheduleRepository.findByTeacherAndPartnerAndDateRange(
                        teacherId, partnerId, dates[0], dates[1])
                .stream().map(ClassSchedule::getClassId).distinct().toList();

        if (classIds.isEmpty()) return List.of();

        // 2. Lấy Classes + StudentClasses
        List<ClassEntity> classes = classRepository.findByIdInWithStudentClasses(classIds);

//        return classes.stream().map(c -> new KidsmoovResponses.ClassDetailDto(
//                c.getId(), c.getTeacherId(), c.getClassName(), c.getPartnerId(), c.getNote(), c.getCapacity(),
//                c.getStudentClasses().stream()
//                        .filter(sc -> !Boolean.TRUE.equals(sc.getIsWithdrawn())) // C# !sl.IsWithdrawn
//                        .map(sc -> new KidsmoovResponses.StudentClassBasicDto(sc.getId().getStudentId(), sc.getClassId(), sc.getRegistrationDate()))
//                        .collect(Collectors.toList())
//        )).collect(Collectors.toList());
        return List.of();
    }

    @Override
    public List<KidsmoovResponses.StudentDto> getStudentsByClassIds(List<Integer> classIds, Integer partnerId) {
        return List.of();
    }
}
