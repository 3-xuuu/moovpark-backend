package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.Readiness;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.Dashboard;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.MonthlySummary;

import java.time.LocalDate;

public interface SatisfactionInsightService {

    Readiness readiness(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId,
                        LocalDate from, LocalDate to);
    Dashboard dashboard(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId, LocalDate from, LocalDate to);

    com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.CourseSurveyStats courseSurveyStats(
            Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId, LocalDate from, LocalDate to);
    MonthlySummary generateMonthlySummary(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId, LocalDate month);
}
