package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.ScheduleService;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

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
@Service
@RequiredArgsConstructor
@Slf4j
public class ScheduleServiceImpl implements ScheduleService {

    private final ClassScheduleRepository scheduleRepository;
    private final ClassRepository classRepository;
    private final TeacherRepository teacherRepository;
    private final PartnerRepository partnerRepository;
    private final LessonRepository lessonRepository;

    /**
     * Request DTO cho tạo lịch tuần — tương đương CreateWeeklyScheduleDto
     */
    public record CreateWeeklyRequest(
            Integer teacherId,
            Integer partnerId,
            LocalDate fromDate,
            LocalDate toDate,
            List<WeeklyScheduleItem> items
    ) {}

    public record WeeklyScheduleItem(
            Integer classId,
            DayOfWeek dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            List<Integer> lessonIds
    ) {}

    /**
     * Kiểm tra xung đột lịch — dịch trực tiếp từ HasConflictAsync().
     *
     * WHY dùng ScheduleStatus enum thay vì string "Scheduled":
     *   C# dùng string magic — Java đổi sang type-safe enum.
     */
    public boolean hasConflict(Integer teacherId, Integer classId,
                               LocalDate date, LocalTime startTime, LocalTime endTime) {
        return scheduleRepository.existsConflict(
                teacherId, classId, date, startTime, endTime, ScheduleStatus.SCHEDULED);
    }

    /**
     * Tạo 1 lịch — tương đương CreateAsync().
     * Throw exception nếu có xung đột (giống C# throw InvalidOperationException).
     */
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

    /**
     * Tạo lịch lặp theo tuần — tương đương CreateWeeklyAsync().
     *
     * Algorithm (giữ nguyên từ C#):
     *   For each item (DayOfWeek, classId, startTime, endTime):
     *     For each date in [fromDate, toDate]:
     *       if date.DayOfWeek != item.DayOfWeek → skip
     *       Check DB conflict → throw if conflict
     *       Check batch-internal conflict → throw if duplicate
     *       Build ClassSchedule và add vào list
     *   SaveAll()
     */
    @Transactional
    public List<ClassSchedule> createWeeklySchedule(CreateWeeklyRequest request) {
        LocalDate from = request.fromDate();
        LocalDate to   = request.toDate();
        List<ClassSchedule> batch = new ArrayList<>();

        for (WeeklyScheduleItem item : request.items()) {

            for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
                if (date.getDayOfWeek() != item.dayOfWeek()) continue;

                final LocalDate currentDate = date; // effectively final cho lambda

                // 1. Kiểm tra xung đột với DB — tương đương C# HasConflictAsync()
                if (hasConflict(request.teacherId(), item.classId(),
                        currentDate, item.startTime(), item.endTime())) {
                    throw new IllegalStateException(
                            "Schedule conflict on %s from %s to %s"
                            .formatted(currentDate, item.startTime(), item.endTime()));
                }

                // 2. Kiểm tra xung đột nội bộ batch — tương đương C# createdSchedules.Any(...)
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

                // 3. Tạo ClassSchedule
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
    public List<ClassSchedule> getSchedulesByPartner(Integer partnerId,
                                                      LocalDate from, LocalDate to) {
        return scheduleRepository.findByPartnerIdAndDateBetween(partnerId, from, to);
    }
}
