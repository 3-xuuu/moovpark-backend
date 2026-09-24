package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.TenantMapRequests.*;
import com.moovpark.moovparkbackend.dto.response.TenantMapResponses.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * TenantMapService — quan ly map cau hinh cua Partner (COMPLEX).
 *
 * Phan vung trach nhiem:
 *   - getBrief: read-only, embed vao PublicTenantResponse cho landing page.
 *   - getAdmin: full payload cho admin partner edit.
 *   - upload/replace/delete: ghi du lieu, BAT BUOC validate ownership
 *     (partnerId tu auth principal == map.partnerId).
 */
public interface TenantMapService {

    /**
     * Brief cho landing page. Tra null khi:
     *   - Partner khong co map config (chua tung upload).
     *   - mode = NONE (partner chu dong opt-out).
     *
     * Caller (TenantServiceImpl) dung null check de quyet dinh co set field
     * map vao PublicTenantResponse hay khong.
     */
    TenantMapBrief getBriefByPartnerId(Integer partnerId, String lang);

    /** Admin GET — luon tra ve (lazy create record neu chua co). */
    TenantMapResponse getAdminMap(Integer partnerId);

    /**
     * Upload anh map moi. Replace anh cu (xoa file cu). Tu set mode = IMAGE_2D
     * sau khi upload thanh cong de FE switch render ngay.
     */
    TenantMapResponse uploadImage(Integer partnerId, MultipartFile file);

    /** Update mode (vi du switch ve SCENE_3D_AUTO de tat custom map). */
    TenantMapResponse updateMode(Integer partnerId, UpdateMapModeRequest req);

    /** Replace toan bo pins. Validate moi zoneId la sub-partner cua partner nay. */
    TenantMapResponse replacePins(Integer partnerId, ReplaceMapPinsRequest req);

    /** Xoa map (xoa anh + pins). Sau khi xoa, getBrief tra null -> FE fallback scene auto. */
    void deleteMap(Integer partnerId);
}
