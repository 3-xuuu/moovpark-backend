package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ConsultationResult;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ParentGrowthProfile;

import java.util.List;

public interface ParentGrowthProfileService {
    List<ParentGrowthProfile> listApproved(Integer studentId, Integer parentId);
    ParentGrowthProfile getApproved(Integer studentId, Integer profileId, Integer parentId);
    byte[] renderApprovedPdf(Integer studentId, Integer profileId, Integer parentId);
    ConsultationResult requestConsultation(Integer studentId, Integer profileId, Integer courseId, Integer parentId);
}
