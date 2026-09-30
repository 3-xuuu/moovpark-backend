package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.AcademicRequests.UpdateCourseInsightsMetadataRequest;
import com.moovpark.moovparkbackend.dto.response.AcademicResponses.CourseInsightsMetadata;

public interface CourseInsightsMetadataService {

    CourseInsightsMetadata update(Integer courseId, Integer partnerId,
                                  UpdateCourseInsightsMetadataRequest request);
}
