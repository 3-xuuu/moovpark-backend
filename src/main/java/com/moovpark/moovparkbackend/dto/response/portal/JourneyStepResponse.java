package com.moovpark.moovparkbackend.dto.response.portal;

public record JourneyStepResponse(
        int index,
        /** Khoá ổn định — FE tự dịch nhãn qua i18n, BE không gửi text tiếng Việt cứng. */
        String key,
        /** done | current | upcoming */
        String status
) {}
