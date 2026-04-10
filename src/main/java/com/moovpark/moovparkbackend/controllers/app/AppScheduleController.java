package com.moovpark.moovparkbackend.controllers.app;

import com.moovpark.moovparkbackend.services.ScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * AppScheduleController — Mobile app endpoints for teacher's schedules, classes, students.
 * WHY tách từ KidsmoovController: Single Responsibility — schedule lookup cho app.
 */
@RestController
@RequestMapping("/api/app/schedules")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "App - Schedules", description = "Teacher schedule, class & student lookup (mobile app)")
public class AppScheduleController {

    private final ScheduleService scheduleService;

    @Operation(summary = "Get schedules for teacher in current week")
    @GetMapping
    public ResponseEntity<?> getSchedules(@RequestParam Integer teacherId,
                                          @RequestParam Integer partnerId) {
        LocalDate today = LocalDate.now();
        LocalDate startOfWeek = today.minusDays(today.getDayOfWeek().getValue() % 7);
        LocalDate endOfWeek = startOfWeek.plusDays(6);

        var schedules = scheduleService.getSchedulesByTeacherAndWeek(teacherId, partnerId, startOfWeek, endOfWeek);
        return ResponseEntity.ok(schedules);
    }

    @Operation(summary = "Get classes for teacher-partner in current week")
    @GetMapping("/classes")
    public ResponseEntity<?> getClasses(@RequestParam Integer teacherId,
                                        @RequestParam Integer partnerId) {
        LocalDate today = LocalDate.now();
        LocalDate startOfWeek = today.minusDays(today.getDayOfWeek().getValue() % 7);
        LocalDate endOfWeek = startOfWeek.plusDays(6);

        var classes = scheduleService.getClassesForTeacher(teacherId, partnerId, startOfWeek, endOfWeek);
        return ResponseEntity.ok(classes);
    }

    @Operation(summary = "Get students in specified classes")
    @GetMapping("/students")
    public ResponseEntity<?> getStudents(@RequestParam List<Integer> classIds,
                                         @RequestParam Integer partnerId) {
        var students = scheduleService.getStudentsByClassIds(classIds, partnerId);
        return ResponseEntity.ok(students);
    }
}
