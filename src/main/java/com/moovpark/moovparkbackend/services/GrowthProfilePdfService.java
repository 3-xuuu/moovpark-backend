package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ParentGrowthProfile;

public interface GrowthProfilePdfService {
    byte[] render(ParentGrowthProfile profile, Integer rootTenantId, Integer branchId);
}
