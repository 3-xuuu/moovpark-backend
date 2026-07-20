package com.moovpark.moovparkbackend.dto.response.portal;

import java.time.LocalDateTime;

public record DocumentVersionResponse(
        int versionNo,
        String fileUrl,
        String changeNote,
        LocalDateTime createdAt
) {}
