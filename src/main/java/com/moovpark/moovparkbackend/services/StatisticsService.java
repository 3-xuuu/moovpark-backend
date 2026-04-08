package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.*;

import java.time.LocalDate;

public interface StatisticsService {

    /**
     * WHY: Heavy aggregation — registrations + attendance + leave + invoices grouped by student.
     * .NET PartnerController.StudentRegistrationStats endpoint.
     */
    StudentStatsResult getStudentRegistrationStats(Integer partnerId);

    /**
     * WHY: Teacher attendance rate = check-ins / scheduled sessions in a month.
     * .NET PartnerController.TeacherMonthlyStatistics endpoint.
     */
    TeacherStatsResult getTeacherMonthlyStats(Integer partnerId, LocalDate fromDate, LocalDate toDate);
}
