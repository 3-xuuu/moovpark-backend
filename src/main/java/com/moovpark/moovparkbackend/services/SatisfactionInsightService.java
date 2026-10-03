package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.Readiness;

import java.time.LocalDate;

public interface SatisfactionInsightService {

    Readiness readiness(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId,
                        LocalDate from, LocalDate to);
}
