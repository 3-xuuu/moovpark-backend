package com.moovpark.moovparkbackend.dto.response.portal;

import java.time.LocalDate;

public record TimelineMilestoneResponse(
        /** Khoá ổn định — FE tự dịch nhãn, BE không gửi text tiếng Việt cứng. */
        String key,
        int sortOrder,
        LocalDate plannedStart,
        LocalDate plannedEnd,
        String status
) {}
