package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

public final class SkillDimensionRequests {

    private SkillDimensionRequests() {}

    /** Tenant chỉ đổi nhãn/thứ tự; canonical key nằm trên path và không được đổi. */
    public record UpsertSkillDimensionOverrideRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 8) Map<String, @NotBlank @Size(max = 120) String> nameI18n,
            @NotNull @Min(0) @Max(10_000) Integer sortOrder
    ) {}
}
