package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.*;
import com.moovpark.moovparkbackend.services.StatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * StatisticsController — Thống kê học sinh và giáo viên.
 * WHY: .NET PartnerController nhồi 2 endpoint thống kê nặng (4000+ LOC controller).
 * Java tách riêng controller để giữ single responsibility.
 */
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
@Tag(name = "Statistics", description = "Student & Teacher Statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;

    @Operation(summary = "Student registration statistics (attendance, leave, invoices)")
    @GetMapping("/students")
    public ResponseEntity<StudentStatsResult> getStudentStats(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(statisticsService.getStudentRegistrationStats(partnerId));
    }

    @Operation(summary = "Teacher monthly statistics (check-in rate)")
    @GetMapping("/teachers")
    public ResponseEntity<TeacherStatsResult> getTeacherStats(
            @RequestParam Integer partnerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return ResponseEntity.ok(statisticsService.getTeacherMonthlyStats(partnerId, fromDate, toDate));
    }
}
