package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.SkillDimensionRequests.UpsertSkillDimensionOverrideRequest;
import com.moovpark.moovparkbackend.dto.response.SkillDimensionResponses.SkillDimensionResponse;

import java.util.List;
import java.util.Set;

public interface SkillDimensionService {

    List<SkillDimensionResponse> getEffectiveDimensions(Integer partnerId);

    SkillDimensionResponse upsertOverride(Integer partnerId, String key,
                                          UpsertSkillDimensionOverrideRequest request);

    void deleteOverride(Integer partnerId, String key);

    /** Canonical key toàn hệ thống; tenant override không thể thêm/xóa key. */
    Set<String> getCanonicalKeys();

    /** Null/blank → null; còn lại normalize và từ chối key ngoài taxonomy. */
    String validateOptionalCanonicalKey(String key);

    /** Normalize, dedupe giữ thứ tự và từ chối key ngoài taxonomy. */
    List<String> validateCanonicalKeys(List<String> keys);
}
