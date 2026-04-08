package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Gán nhiều học sinh vào 1 lớp cùng lúc. */
public record BulkAssignRequest(
        @NotNull Integer classId,
        @NotEmpty List<Integer> studentIds
) {}
