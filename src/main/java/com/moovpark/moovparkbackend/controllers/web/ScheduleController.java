package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.CreateScheduleRequest;
import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.CreateWeeklyScheduleRequest;
import com.moovpark.moovparkbackend.services.ScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/schedules")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Schedules", description = "Class schedule management")
public class ScheduleController {

    private final ScheduleService scheduleService;

    @Operation(summary = "Create a single class schedule")
    @PostMapping
    public ResponseEntity<?> createSchedule(@Valid @RequestBody CreateScheduleRequest request) {
        try {
            var schedule = scheduleService.createSchedule(
                    request.teacherId(), request.classId(), request.partnerId(),
                    request.date(), request.startTime(), request.endTime());
            return ResponseEntity.ok(Map.of("success", true, "data", schedule));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (Exception ex) {
//            log.error("Unexpected error in schedule operation", ex);
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Server error: " + ex.getMessage()));
        }
    }

    @Operation(summary = "Create recurring weekly schedules")
    @PostMapping("/weekly")
    public ResponseEntity<?> createWeekly(@Valid @RequestBody CreateWeeklyScheduleRequest request) {
        try {
            var schedules = scheduleService.createWeeklySchedule(request);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", schedules.size() + " schedules created.",
                    "data", schedules));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (Exception ex) {
//            log.error("Unexpected error in schedule operation", ex);
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Server error: " + ex.getMessage()));
        }
    }

    @Operation(summary = "Get schedules by partner and date range")
    @GetMapping("/by-partner/{partnerId}")
    public ResponseEntity<?> getByPartner(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        LocalDate fromDate = from != null ? from : LocalDate.now().minusDays(7);
        LocalDate toDate = to != null ? to : LocalDate.now().plusDays(30);

        var schedules = scheduleService.getSchedulesByPartner(partnerId, fromDate, toDate);
        return ResponseEntity.ok(schedules);
    }

    @Operation(summary = "Get schedules for a class")
    @GetMapping("/by-class/{classId}")
    public ResponseEntity<?> getByClass(@PathVariable Integer classId) {
        return ResponseEntity.ok(scheduleService.getSchedulesByClass(classId));
    }

    @Operation(summary = "Get schedules for a teacher")
    @GetMapping("/by-teacher/{teacherId}")
    public ResponseEntity<?> getByTeacher(
            @PathVariable Integer teacherId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(scheduleService.getSchedulesByTeacher(teacherId, from, to));
    }

    @Operation(summary = "Get lessons by course")
    @GetMapping("/lessons/{courseId}")
    public ResponseEntity<?> getLessonsByCourse(@PathVariable Integer courseId) {
        return ResponseEntity.ok(scheduleService.getLessonsByCourse(courseId));
    }
}
