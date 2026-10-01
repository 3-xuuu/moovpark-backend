package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.StudentGrowthProfile.RoadmapStep;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile.SkillInsight;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class GrowthProfileRequests {
    private GrowthProfileRequests() {}

    public record GenerateGrowthProfileRequest(
            @Size(min = 2, max = 8) String lang
    ) {}

    public record UpdateGrowthProfileRequest(
            @NotBlank @Size(max = 5000) String overview,
            @NotNull @Size(max = 50) List<SkillInsight> skillInsights,
            @NotNull @Size(min = 1, max = 5) List<@NotBlank @Size(max = 500) String> learningStyle,
            @NotNull @Size(min = 3, max = 3) List<RoadmapStep> roadmap,
            @NotNull @Size(min = 3, max = 5) List<@NotBlank @Size(max = 500) String> parentTips
    ) {}

    public record ReviewGrowthProfileRequest(
            @NotBlank String status
    ) {}
}
