package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests;
import com.moovpark.moovparkbackend.dto.response.KidsmoovResponses;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Lesson;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.services.ScheduleService;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class ScheduleServiceImpl implements ScheduleService {

    private final ClassScheduleRepository scheduleRepository;
    private final ClassRepository classRepository;
    private final LessonRepository lessonRepository;
    private final AttachmentRepository attachmentRepository;
    private final StudentClassRepository studentClassRepository;
    private final PartnerRepository partnerRepository;

    @Override
    public boolean hasConflict(Integer teacherId, Integer classId,
                                LocalDate date, LocalTime startTime, LocalTime endTime) {
        return scheduleRepository.existsConflict(
                teacherId, classId, date, startTime, endTime, ScheduleStatus.SCHEDULED);
    }

    @Override
    @Transactional
    public ClassSchedule createSchedule(Integer teacherId, Integer classId, Integer courseId,
                                        Integer partnerId, LocalDate date,
                                        LocalTime startTime, LocalTime endTime) {

        if (hasConflict(teacherId, classId, date, startTime, endTime)) {
            throw new IllegalStateException("Schedule conflict detected!");
        }

        ClassSchedule schedule = ClassSchedule.builder()
                .teacherId(teacherId)
                .classId(classId)
                .courseId(courseId)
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
    public ClassSchedule updateSchedule(Integer scheduleId, KidsmoovRequests.UpdateScheduleRequest request) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Schedule not found"));

        Integer newTeacherId = request.teacherId() != null ? request.teacherId() : schedule.getTeacherId();
        LocalTime newStartTime = request.startTime() != null ? request.startTime() : schedule.getStartTime();
        LocalTime newEndTime = request.endTime() != null ? request.endTime() : schedule.getEndTime();

        // Check conflicts excluding self
        if (scheduleRepository.existsConflictExclude(
                schedule.getId(), newTeacherId, schedule.getClassId(), schedule.getDate(), newStartTime, newEndTime, ScheduleStatus.SCHEDULED)) {
            throw new IllegalStateException("Schedule conflict detected for the updated time/teacher!");
        }

        schedule.setTeacherId(newTeacherId);
        schedule.setStartTime(newStartTime);
        schedule.setEndTime(newEndTime);
        if (request.status() != null) {
            schedule.setStatus(ScheduleStatus.valueOf(request.status()));
        }

        return scheduleRepository.save(schedule);
    }

    @Override
    @Transactional
    public void deleteSchedule(Integer scheduleId) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Schedule not found"));
        scheduleRepository.delete(schedule);
    }

    @Override
    @Transactional
    public void deleteSchedulesByWeek(LocalDate fromDate, LocalDate toDate, Integer classId) {
        List<ClassSchedule> schedules = scheduleRepository.findByClassId(classId).stream()
                .filter(s -> !s.getDate().isBefore(fromDate) && !s.getDate().isAfter(toDate))
                .collect(Collectors.toList());

        scheduleRepository.deleteAll(schedules);
    }

    @Override
    @Transactional
    public List<KidsmoovResponses.ScheduleDto> createWeeklySchedule(KidsmoovRequests.CreateWeeklyScheduleRequest request) {
        LocalDate from = request.fromDate();
        LocalDate to = request.toDate();
        List<ClassSchedule> batch = new ArrayList<>();

        for (var item : request.items()) {
            DayOfWeek itemDay = item.dayOfWeek();

            for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
                if (date.getDayOfWeek() != itemDay) continue;

                LocalDate currentDate = date;
//                log.info("Checking conflict for teacher {} and class {} on {} at {} - {}",
//                        request.teacherId(), item.classId(), currentDate, item.startTime(), item.endTime());

                if (hasConflict(request.teacherId(), item.classId(),
                        currentDate, item.startTime(), item.endTime())) {
                    throw new IllegalStateException("Schedule conflict detected on %s at %s - %s. It seems the teacher or class is already busy at this time."
                            .formatted(currentDate, item.startTime(), item.endTime()));
                }

                // Internal batch conflict check
                boolean internalConflict = batch.stream().anyMatch(s ->
                        s.getDate().equals(currentDate)
                        && (s.getTeacherId().equals(request.teacherId()) || s.getClassId().equals(item.classId()))
                        && item.startTime().isBefore(s.getEndTime())
                        && item.endTime().isAfter(s.getStartTime())
                );

                if (internalConflict) {
                    throw new IllegalStateException("Batch duplicate conflict on %s at %s. You've added overlapping slots in the same form."
                            .formatted(currentDate, item.startTime()));
                }

                ClassSchedule schedule = ClassSchedule.builder()
                        .teacherId(request.teacherId())
                        .classId(item.classId())
                        .courseId(item.courseId())
                        .partnerId(request.partnerId())
                        .date(currentDate)
                        .startTime(item.startTime())
                        .endTime(item.endTime())
                        .status(ScheduleStatus.SCHEDULED)
                        .build();

                batch.add(schedule);
            }
        }

        List<ClassSchedule> saved = scheduleRepository.saveAll(batch);
        return saved.stream().map(s -> mapToDto(s, null)).collect(Collectors.toList());
    }

    @Override
    public List<Lesson> getLessonsByCourse(Integer courseId) {
        return lessonRepository.findByCourseId(courseId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.ScheduleDto> getSchedulesByPartner(Integer partnerId, LocalDate from, LocalDate to) {
        List<ClassSchedule> schedules = scheduleRepository.findByPartnerIdAndDateBetween(partnerId, from, to);
        return schedules.stream().map(cs -> mapToDto(cs, null)).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.ScheduleDto> getSchedulesByComplex(Integer complexId, LocalDate from, LocalDate to) {
        // Collect all IDs: Complex + all its children (Zones)
        List<Integer> allIds = new ArrayList<>();
        allIds.add(complexId);
        allIds.addAll(partnerRepository.findIdsByParentId(complexId));

        List<ClassSchedule> schedules = scheduleRepository.findByPartnerIdInAndDateBetween(allIds, from, to);
        return schedules.stream().map(cs -> mapToDto(cs, null)).collect(Collectors.toList());
    }

    @Override
    public List<ClassSchedule> getSchedulesByClass(Integer classId) {
        return scheduleRepository.findByClassId(classId);
    }

    @Override
    public List<ClassSchedule> getSchedulesByTeacher(Integer teacherId, LocalDate from, LocalDate to) {
        return scheduleRepository.findByTeacherIdAndDateBetween(teacherId, from, to);
    }

    @Override
    public List<KidsmoovResponses.ScheduleDto> getSchedulesByTeacherAndWeek(Integer teacherId, Integer partnerId, LocalDate weekStart, LocalDate weekEnd) {
        LocalDate[] dates = ResolveDateRange.resolveDateRange(weekStart, weekEnd);

        List<ClassSchedule> schedules = scheduleRepository.findByTeacherAndPartnerAndDateRange(
                teacherId, partnerId, dates[0], dates[1]);

        return schedules.stream().map(cs -> mapToDto(cs, null)).collect(Collectors.toList());
    }

    private KidsmoovResponses.ScheduleDto mapToDto(ClassSchedule cs, Integer filterParentId) {
        List<KidsmoovResponses.LessonDto> lessons = cs.getScheduleLessons() != null ? cs.getScheduleLessons().stream()
                .filter(l -> l.getLesson() != null)
                .map(l -> {
                    var lesson = l.getLesson();
                    var atts = attachmentRepository.findByAttachableTypeAndAttachableId(AttachableType.LESSON, lesson.getId())
                            .stream()
                            .map(a -> new KidsmoovResponses.AttachmentDto(a.getId(), a.getFileUrl(), a.getFileType(), a.getDescription()))
                            .collect(Collectors.toList());

                    return new KidsmoovResponses.LessonDto(
                            lesson.getId(), cs.getId(), lesson.getCourseId(),
                            lesson.getTitle(), lesson.getContent(), atts
                    );
                }).collect(Collectors.toList()) : List.of();

        List<KidsmoovResponses.StudentDto> students = cs.getClassEntity() != null && cs.getClassEntity().getStudentClasses() != null
                ? cs.getClassEntity().getStudentClasses().stream()
                .filter(sc -> sc.getStudent() != null)
                .filter(sc -> filterParentId == null || filterParentId.equals(sc.getStudent().getParentId())) // Filter by parent
                .map(sc -> {
                    var s = sc.getStudent();
                    return new KidsmoovResponses.StudentDto(
                            s.getId(), s.getParentId(), s.getPartnerId(),
                            s.getFullName(), s.getGender() != null ? s.getGender().name() : null, s.getCccd(),
                            s.getDateOfBirth(), s.getStatus(), s.getDescriptionJson(),
                            List.of() // Skip nested mapping to avoid recursion
                    );
                }).collect(Collectors.toList()) : List.of();

        return new KidsmoovResponses.ScheduleDto(
                cs.getId(), cs.getClassId(),
                cs.getClassEntity() != null ? cs.getClassEntity().getClassName() : "N/A",
                cs.getTeacherId(),
                cs.getTeacher() != null ? cs.getTeacher().getFullName() : "N/A",
                cs.getPartnerId(),
                cs.getPartner() != null ? cs.getPartner().getName() : "N/A",
                cs.getCourseId(),
                cs.getCourse() != null ? cs.getCourse().getTitle() : null,
                cs.getDate(), cs.getStartTime(), cs.getEndTime(),
                cs.getStatus() != null ? cs.getStatus().name() : null,
                cs.getScheduleLessons() != null ? cs.getScheduleLessons().stream()
                        .map(l -> new KidsmoovResponses.ScheduleLessonDto(l.getLessonId(), cs.getId()))
                        .collect(Collectors.toList()) : List.of(),
                lessons,
                students
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.ScheduleDto> getSchedulesByParentAndDateRange(
            Integer parentId, Integer partnerId, LocalDate fromDate, LocalDate toDate) {

        // WHY normalize date range ở đây: mobile có thể gửi toDate < fromDate
        //      do timezone offset. ResolveDateRange handle edge case đó.
        LocalDate[] dates = ResolveDateRange.resolveDateRange(fromDate, toDate);

        List<ClassSchedule> schedules = scheduleRepository.findByParentAndPartnerAndDateRange(
                parentId, partnerId, dates[0], dates[1]);

        return schedules.stream().map(cs -> mapToDto(cs, parentId)).collect(Collectors.toList());
    }

    @Override
    public List<KidsmoovResponses.ClassDetailDto> getClassesForTeacher(Integer teacherId, Integer partnerId, LocalDate weekStart, LocalDate weekEnd) {
        LocalDate[] dates = ResolveDateRange.resolveDateRange(weekStart, weekEnd);

        List<Integer> classIds = scheduleRepository.findByTeacherAndPartnerAndDateRange(
                        teacherId, partnerId, dates[0], dates[1])
                .stream().map(ClassSchedule::getClassId).distinct().toList();

        if (classIds.isEmpty()) return List.of();

        List<ClassEntity> classes = classRepository.findByIdInWithStudents(classIds);

        return classes.stream().map(c -> new KidsmoovResponses.ClassDetailDto(
                c.getId(), c.getTeacherId(), c.getClassName(), c.getPartnerId(), c.getNote(), c.getCapacity(),
                c.getStudentClasses().stream()
                        .map(s -> new KidsmoovResponses.StudentClassBasicDto(s.getStudentId(), c.getId(), s.getRegistrationDate()))
                        .collect(Collectors.toList())
        )).collect(Collectors.toList());
    }

    @Override
    public List<KidsmoovResponses.StudentDto> getStudentsByClassIds(List<Integer> classIds, Integer partnerId) {
        if (classIds == null || classIds.isEmpty()) return List.of();

        // Lấy tất cả student-class mapping của các class này
        List<ClassEntity> classes = classRepository.findByIdInWithStudents(classIds);

        // Thu thập student duy nhất từ class mapping
        return classes.stream()
                .flatMap(c -> c.getStudentClasses().stream())
                .filter(sc -> sc.getStudent() != null)
                .map(sc -> sc.getStudent())
                .distinct() // Tránh trùng học sinh học nhiều class (nếu có)
                .filter(s -> partnerId == null || partnerId.equals(s.getPartnerId()))
                .map(s -> new KidsmoovResponses.StudentDto(
                        s.getId(), s.getParentId(), s.getPartnerId(),
                        s.getFullName(),
                        s.getGender() != null ? s.getGender().name() : null,
                        s.getCccd(),
                        s.getDateOfBirth(),
                        s.getStatus(),
                        s.getDescriptionJson(),
                        s.getStudentClasses().stream()
                                .map(sc -> new KidsmoovResponses.StudentClassBasicDto(sc.getStudentId(), sc.getClassId(), sc.getRegistrationDate()))
                                .collect(Collectors.toList())
                ))
                .collect(Collectors.toList());
    }
}
