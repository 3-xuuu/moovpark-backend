package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ReportTemplateSkillSuggestionRequests.ReviewRequest;
import com.moovpark.moovparkbackend.dto.response.ReportTemplateSkillSuggestionResponses.SkillSuggestionResponse;

import java.util.List;

public interface ReportTemplateSkillSuggestionService {

    List<SkillSuggestionResponse> generate(Integer templateId, Integer rootTenantId, Integer branchId);

    List<SkillSuggestionResponse> list(Integer templateId, Integer rootTenantId, Integer branchId);

    List<SkillSuggestionResponse> review(Integer templateId, ReviewRequest request,
                                         Integer rootTenantId, Integer branchId, Integer reviewerId);
}
