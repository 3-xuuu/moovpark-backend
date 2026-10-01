package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.GrowthProfileContext;

public interface GrowthProfileService {

    GrowthProfileContext getContext(Integer studentId, Integer rootTenantId, Integer branchId);
}
