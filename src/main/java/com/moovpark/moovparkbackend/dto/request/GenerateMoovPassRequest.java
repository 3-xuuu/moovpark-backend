package com.moovpark.moovparkbackend.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateMoovPassRequest {
    @NotBlank(message = "Please select a user.")
    private String userId;

    private Long classId;

    @NotNull(message = "Please enter quantity.")
    @Min(value = 1, message = "Quantity must be at least 1.")
    @Max(value = 1000, message = "Quantity must be at most 1000.")
    @Builder.Default
    private int quantity = 1;

    private int passCategory; // 1 = Entry, 2 = Class
}
