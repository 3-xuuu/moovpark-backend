package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.BannerResponses.BannerResponse;
import com.moovpark.moovparkbackend.services.BannerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * BannerController — Quản lý banner quảng cáo của Partner.
 * WHY: Mỗi partner có tối đa 3 banner active (business rule từ .NET legacy).
 */
@RestController
@RequestMapping("/api/partners/{partnerId}/banners")
@RequiredArgsConstructor
@Tag(name = "Banners", description = "Partner Banner Management")
public class BannerController {

    private final BannerService bannerService;

    @Operation(summary = "Get all banners for a partner")
    @GetMapping
    public ResponseEntity<List<BannerResponse>> getBanners(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(bannerService.getBanners(partnerId));
    }

    @Operation(summary = "Get banner details")
    @GetMapping("/{id}")
    public ResponseEntity<BannerResponse> getBanner(
            @PathVariable Integer partnerId, @PathVariable Integer id) {
        return ResponseEntity.ok(bannerService.getBanner(id, partnerId));
    }

    @Operation(summary = "Upload a new banner image")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BannerResponse> saveBanner(
            @PathVariable Integer partnerId,
            @RequestPart("image") MultipartFile imageFile,
            @RequestParam(required = false) String link) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bannerService.saveBanner(partnerId, imageFile, link));
    }

    @Operation(summary = "Toggle banner active status (max 3 active)")
    @PatchMapping("/{id}/toggle-active")
    public ResponseEntity<BannerResponse> toggleActive(
            @PathVariable Integer partnerId, @PathVariable Integer id) {
        return ResponseEntity.ok(bannerService.toggleActive(id, partnerId));
    }

    @Operation(summary = "Delete a banner and its image file")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBanner(@PathVariable Integer partnerId, @PathVariable Integer id) {
        bannerService.deleteBanner(id, partnerId);
    }
}
