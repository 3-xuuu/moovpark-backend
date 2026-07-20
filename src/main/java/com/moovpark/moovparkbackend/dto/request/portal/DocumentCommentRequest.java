package com.moovpark.moovparkbackend.dto.request.portal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DocumentCommentRequest(
        @NotBlank(message = "Clause reference is required")
        String clauseRef,

        @NotBlank(message = "Comment body is required")
        @Size(max = 4000)
        String body
) {}
