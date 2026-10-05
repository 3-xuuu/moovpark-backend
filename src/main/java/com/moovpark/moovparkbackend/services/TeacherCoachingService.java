package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Readiness;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Snapshot;

import java.time.LocalDate;

public interface TeacherCoachingService {
    Readiness readiness(Integer rootTenantId, Integer teacherId, LocalDate month);
    Snapshot generate(Integer rootTenantId, Integer teacherId, LocalDate month);
}
