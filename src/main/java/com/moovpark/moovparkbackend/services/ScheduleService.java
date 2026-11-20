package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests;
import com.moovpark.moovparkbackend.dto.response.KidsmoovResponses;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Lesson;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface ScheduleService {
    boolean hasConflict(Integer teacherId, Integer classId,
            LocalDate date, LocalTime startTime, LocalTime endTime);

    ClassSchedule createSchedule(Integer teacherId, Integer classId, Integer courseId,
            Integer partnerId, LocalDate date,
            LocalTime startTime, LocalTime endTime,
            List<Integer> lessonIds);

    List<KidsmoovResponses.ScheduleDto> createWeeklySchedule(
            KidsmoovRequests.CreateWeeklyScheduleRequest request);

    ClassSchedule updateSchedule(Integer scheduleId, KidsmoovRequests.UpdateScheduleRequest request);
    void deleteSchedule(Integer scheduleId);
    void deleteSchedulesByWeek(LocalDate from, LocalDate to, Integer classId);

    List<Lesson> getLessonsByCourse(Integer courseId);

    List<KidsmoovResponses.ScheduleDto> getSchedulesByPartner(Integer partnerId,
            LocalDate from, LocalDate to);

    List<KidsmoovResponses.ScheduleDto> getSchedulesByComplex(Integer complexId,
            LocalDate from, LocalDate to);

    /**
     * [PUBLIC] Lấy schedule của 1 partner cho landing page — KHÔNG kèm PII students.
     *
     * <p><b>WHY tách method riêng so với {@link #getSchedulesByPartner}:</b>
     * Public endpoint không được leak {@code StudentDto} (chứa cccd, dateOfBirth).
     * Return type {@link KidsmoovResponses.PublicScheduleDto} không có field
     * {@code studentList} → compile-time guarantee.</p>
     */
    List<KidsmoovResponses.PublicScheduleDto> getPublicSchedulesByPartner(Integer partnerId,
            LocalDate from, LocalDate to);

    /**
     * [PUBLIC] Lấy schedule gộp Complex + zones cho landing page — KHÔNG kèm PII.
     */
    List<KidsmoovResponses.PublicScheduleDto> getPublicSchedulesByComplex(Integer complexId,
            LocalDate from, LocalDate to);

    /** TC-J-267: PII-safe schedule for the public class timetable. */
    List<KidsmoovResponses.PublicScheduleDto> getPublicSchedulesByClass(Integer classId);

    List<ClassSchedule> getSchedulesByClass(Integer classId);

    List<ClassSchedule> getSchedulesByTeacher(Integer teacherId, LocalDate from, LocalDate to);

    List<KidsmoovResponses.ScheduleDto> getSchedulesByTeacherAndWeek(Integer teacherId, Integer partnerId,
            LocalDate weekStart, LocalDate weekEnd);

    List<KidsmoovResponses.ClassDetailDto> getClassesForTeacher(Integer teacherId, Integer partnerId,
            LocalDate weekStart, LocalDate weekEnd);

    List<KidsmoovResponses.StudentDto> getStudentsByClassIds(List<Integer> classIds, Integer partnerId);

    /**
     * [APP] Lấy schedule theo Parent + Partner trong khoảng ngày.
     * Dùng cho màn hình lịch học của app phụ huynh (parent app).
     */
    List<KidsmoovResponses.ScheduleDto> getSchedulesByParentAndDateRange(Integer parentId, Integer partnerId,
            LocalDate fromDate, LocalDate toDate);
}
