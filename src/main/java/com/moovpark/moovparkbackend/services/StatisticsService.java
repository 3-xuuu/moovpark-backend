package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.StudentStatsResult;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.TeacherStatsResult;

import java.time.LocalDate;

public interface StatisticsService {

    StudentStatsResult getStudentRegistrationStats(Integer partnerId);

    TeacherStatsResult getTeacherMonthlyStats(Integer partnerId, LocalDate fromDate, LocalDate toDate);

    // ──── System Admin ────
    com.moovpark.moovparkbackend.dto.response.StatisticsResponses.SystemOverviewStats getSystemOverviewStats();
}
