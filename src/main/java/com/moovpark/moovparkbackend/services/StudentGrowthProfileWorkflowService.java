package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.GrowthProfileRequests.UpdateGrowthProfileRequest;
import com.moovpark.moovparkbackend.dto.response.StudentGrowthProfileResponses.GrowthProfileDetail;

import java.util.List;

public interface StudentGrowthProfileWorkflowService {
    GrowthProfileDetail generate(Integer studentId, String requestedLang, Integer rootTenantId,
                                 Integer branchId, Integer generatedByUserId);
    List<GrowthProfileDetail> list(Integer studentId, Integer rootTenantId, Integer branchId);
    GrowthProfileDetail get(Integer id, Integer rootTenantId, Integer branchId);
    GrowthProfileDetail update(Integer id, UpdateGrowthProfileRequest request, Integer rootTenantId,
                               Integer branchId, Integer actingUserId, boolean teacher);
    GrowthProfileDetail review(Integer id, String status, Integer rootTenantId, Integer branchId,
                               Integer reviewerUserId);
}
