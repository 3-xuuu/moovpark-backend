package com.moovpark.moovparkbackend.dto.response.portal;

import java.time.LocalDateTime;

public record DocumentCommentResponse(
        Long id,
        String clauseRef,
        String body,
        String authorType,
        boolean resolved,
        LocalDateTime createdAt
) {}
