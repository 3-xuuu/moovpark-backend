package com.moovpark.moovparkbackend.dto.request.portal;

import jakarta.validation.constraints.NotBlank;

public record NegotiationRequest(
        // category/title/details là cột NOT NULL: thiếu thì 400, không để rơi xuống DB thành 500 (TC-J-228).
        @NotBlank String category,
        @NotBlank String title,
        @NotBlank String details,
        String justification,
        String priority
) {}
