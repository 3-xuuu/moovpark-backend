package com.moovpark.moovparkbackend.dto.response.portal;

import java.util.List;

public record PartnerRegistrationResponse(
        boolean success,
        String message,
        Integer registrationId,
        List<CatalogDownload> catalogDownloads
) {
    public PartnerRegistrationResponse(boolean success, String message, Integer registrationId) {
        this(success, message, registrationId, List.of());
    }

    public record CatalogDownload(String id, String path) {}
}
