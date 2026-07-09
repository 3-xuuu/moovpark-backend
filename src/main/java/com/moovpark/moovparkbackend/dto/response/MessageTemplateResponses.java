package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

public class MessageTemplateResponses {

    @Builder
    public record TemplateResponse(
            Integer id,
            /** Node sở hữu — chủ trung tâm cần biết kịch bản này của chi nhánh nào. */
            Integer partnerId,
            String partnerName,
            String category,
            String title,
            String body,
            Integer sortOrder,
            Boolean active,
            /** Số lần được chèn. Phân biệt kịch bản hữu ích với kịch bản chủ trường tưởng là hữu ích. */
            Integer usageCount
    ) {}
}
