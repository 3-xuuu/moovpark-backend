package com.moovpark.moovparkbackend.dto.response;

import java.util.Map;

public final class SkillDimensionResponses {

    private SkillDimensionResponses() {}

    /** Effective value sau khi áp tenant override lên bộ mặc định toàn hệ thống. */
    public record SkillDimensionResponse(
            Integer id,
            String key,
            String name,
            Map<String, String> nameI18n,
            int sortOrder,
            boolean overridden
    ) {}
}
