package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.*;
import com.moovpark.moovparkbackend.services.ScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * ScheduleController — quản lý lịch học.
 *
 * Mapping từ C# (PartnerController + IScheduleService):
 *   POST /create-schedule         → POST /api/schedules
 *   POST /create-weekly-schedule  → POST /api/schedules/weekly
 *   GET  /schedules-by-class      → GET  /api/schedules/by-class/{classId}
 *   GET  /schedules-by-partner    → GET  /api/schedules/by-partner/{partnerId}
 *
 * WHY @Valid + record:
 *   C# dùng [FromBody] + manual null check trong controller.
 *   Spring @Valid + Bean Validation tự động reject invalid input → cleaner code.
 */
@RestController
@RequestMapping("/api/schedules")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Schedules", description = "Class schedule management")
public class ScheduleController {

    private final ScheduleService scheduleService;

    /**
     * POST /api/schedules
     * Tạo 1 buổi học
     */
    @Operation(summary = "Create a single class schedule")
    @PostMapping
    public ResponseEntity<?> createSchedule(@Valid @RequestBody CreateScheduleRequest request) {
        try {
            var schedule = scheduleService.createSchedule(
                    request.teacherId(), request.classId(), request.partnerId(),
                    request.date(), request.startTime(), request.endTime());
            return ResponseEntity.ok(Map.of("success", true, "data", schedule));
        } catch (IllegalStateException ex) {
            // Conflict — schedule overlap
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    /**
     * POST /api/schedules/weekly
     * Tương đương IScheduleService.CreateWeeklyAsync() — tạo lịch lặp theo tuần
     */
    @Operation(summary = "Create recurring weekly schedules")
    @PostMapping("/weekly")
    public ResponseEntity<?> createWeekly(@Valid @RequestBody CreateWeeklyScheduleRequest request) {
        try {
            // Convert DTO → Service request
            var items = request.items().stream().map(item ->
                    new ScheduleService.WeeklyScheduleItem(
                            item.classId(),
                            item.dayOfWeek(),
                            item.startTime(),
                            item.endTime(),
                            item.lessonIds()
                    )
            ).toList();

            var serviceRequest = new ScheduleService.CreateWeeklyRequest(
                    request.teacherId(), request.partnerId(),
                    request.fromDate(), request.toDate(), items);

            var schedules = scheduleService.createWeeklySchedule(serviceRequest);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", schedules.size() + " schedules created.",
                    "data", schedules
            ));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    /**
     * GET /api/schedules/by-partner/{partnerId}?from=&to=
     * Lấy lịch theo partner và khoảng ngày
     */
    @Operation(summary = "Get schedules by partner and date range")
    @GetMapping("/by-partner/{partnerId}")
    public ResponseEntity<?> getByPartner(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {

        LocalDate fromDate = from != null ? from : LocalDate.now().minusDays(7);
        LocalDate toDate   = to   != null ? to   : LocalDate.now().plusDays(30);

        var schedules = scheduleService.getSchedulesByPartner(partnerId, fromDate, toDate);
        return ResponseEntity.ok(schedules);
    }

    /**
     * GET /api/schedules/lessons/{courseId}
     * Lấy danh sách lessons của một course
     */
    @Operation(summary = "Get lessons by course")
    @GetMapping("/lessons/{courseId}")
    public ResponseEntity<?> getLessonsByCourse(@PathVariable Integer courseId) {
        return ResponseEntity.ok(scheduleService.getLessonsByCourse(courseId));
    }
}
