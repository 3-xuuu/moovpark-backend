package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public class DataDeletionRequestResponses {

    public record Item(
            Integer id,
            Integer studentId,
            String studentName,
            Integer parentId,
            String parentName,
            String reason,
            String status,
            LocalDateTime createdAt,
            LocalDateTime resolvedAt,
            Integer resolvedByUserId,
            String resolutionNote
    ) {}

    public record ItemPage(
            List<Item> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}
}
