package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Response DTOs cho Tenant Map API.
 *
 * WHY tach record TenantMapBrief khoi TenantMapResponse?
 *   -> Brief duoc embed vao PublicTenantResponse (1 RTT cho landing). Khong
 *      can id/timestamps cho FE render. Full response dung cho admin endpoint
 *      khi partner edit (can id de bind form).
 */
public class TenantMapResponses {

    /**
     * Brief — embed vao PublicTenantResponse cho landing page.
     */
    public record TenantMapBrief(
            String mode,                 // "IMAGE_2D" | "SCENE_3D_AUTO" | "NONE"
            String imageUrl,             // null khi mode != IMAGE_2D
            Integer naturalWidth,
            Integer naturalHeight,
            List<MapPinBrief> pins
    ) {}

    /**
     * Pin brief cho landing — gan voi zone qua zoneId, FE da co zone data
     * tu PublicTenantResponse.subPartners -> chi can zoneId la du.
     */
    public record MapPinBrief(
            Integer id,
            Integer zoneId,
            /** % theo width cua anh, 0..100. */
            double xPercent,
            double yPercent,
            /** Override label. Null -> FE dung Zone.name. */
            String customLabel,
            String iconKey,
            int displayOrder
    ) {}

    /**
     * Full response cho admin — co them metadata edit cua map.
     */
    public record TenantMapResponse(
            Integer id,
            Integer partnerId,
            String mode,
            String imageUrl,
            Integer naturalWidth,
            Integer naturalHeight,
            List<MapPinResponse> pins
    ) {}

    /**
     * Pin response cho admin — kem zone snapshot de UI hien preview
     * (avatar + name) khong phai re-fetch tung zone.
     */
    public record MapPinResponse(
            Integer id,
            Integer zoneId,
            String zoneName,
            String zoneAvatarUrl,
            double xPercent,
            double yPercent,
            String customLabel,
            String iconKey,
            int displayOrder
    ) {}
}
