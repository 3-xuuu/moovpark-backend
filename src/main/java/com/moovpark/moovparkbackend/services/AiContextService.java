package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AiContextResponse;

/**
 * AiContextService — cung cấp gói kiến thức public theo partnerId cho Moov AI.
 */
public interface AiContextService {

    /**
     * Lấy context AI cho 1 partner.
     *
     * @param partnerId id trung tâm (widget FE gửi kèm câu hỏi).
     * @param lang      ngôn ngữ mong muốn; null/blank → suy theo country partner.
     * @return gói dữ liệu public đã localize.
     */
    AiContextResponse getContext(Integer partnerId, String lang);
}
