package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

/**
 * Request DTOs cho admin Tenant Map API.
 *
 * WHY tach upload anh khoi save pins?
 *   -> Upload anh la multipart/form-data, save pins la application/json.
 *      Tron 2 trong 1 endpoint phai xai @ModelAttribute kem json string ->
 *      kho test, swagger UI hien thi xau. Tach 2 endpoint:
 *        PUT /map/image  (multipart, replace image)
 *        PUT /map/pins   (json, replace pins)
 *      Tu nhien hon, dung HTTP semantics (PUT = replace toan bo).
 */
public class TenantMapRequests {

    /**
     * Update mode + (optional) clear image URL khi switch ve SCENE_3D_AUTO/NONE.
     */
    public record UpdateMapModeRequest(
            @NotBlank
            @Pattern(regexp = "IMAGE_2D|SCENE_3D_AUTO|NONE",
                    message = "mode must be IMAGE_2D, SCENE_3D_AUTO or NONE")
            String mode
    ) {}

    /**
     * Replace toan bo pins cua map. PUT semantics — service xoa cu insert moi.
     *
     * WHY replace thay vi PATCH per-pin?
     *   -> Editor UI cua partner la "drag pin → save all". Diff per-pin tang
     *      complexity FE+BE ma khong them gia tri (so pin nho ~5-15).
     */
    public record ReplaceMapPinsRequest(
            @Valid
            @NotNull
            @Size(max = 50, message = "max 50 pins per map")
            List<MapPinInput> pins
    ) {}

    public record MapPinInput(
            @NotNull Integer zoneId,
            @NotNull
            @DecimalMin(value = "0.0", message = "xPercent must be >= 0")
            @DecimalMax(value = "100.0", message = "xPercent must be <= 100")
            Double xPercent,
            @NotNull
            @DecimalMin(value = "0.0", message = "yPercent must be >= 0")
            @DecimalMax(value = "100.0", message = "yPercent must be <= 100")
            Double yPercent,
            @Size(max = 120) String customLabel,
            @Size(max = 40)  String iconKey,
            Integer displayOrder
    ) {}
}
