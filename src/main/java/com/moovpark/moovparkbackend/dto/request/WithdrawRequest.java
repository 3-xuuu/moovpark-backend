package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Rút học sinh khỏi các lớp — set isWithdrawn flag. */
public record WithdrawRequest(
        @NotNull Integer studentId,
        @NotEmpty List<Integer> classIds
) {}
