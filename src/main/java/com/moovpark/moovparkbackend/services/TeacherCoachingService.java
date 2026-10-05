package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Readiness;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Snapshot;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.MissingDataSummary;

import java.time.LocalDate;

public interface TeacherCoachingService {
    Readiness readiness(Integer rootTenantId, Integer teacherId, LocalDate month);
    Snapshot generate(Integer rootTenantId, Integer teacherId, LocalDate month);

    MissingDataSummary missingData(Integer rootTenantId, Integer teacherId, LocalDate month);
}
