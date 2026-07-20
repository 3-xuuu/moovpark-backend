package com.moovpark.moovparkbackend.dto.response.portal;

public record PortalDocumentItemResponse(
        /** Khoá ổn định — FE dịch tiêu đề/mô tả qua t.legal.docs[key], BE chỉ biết URL. */
        String key,
        String url
) {}
