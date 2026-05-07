package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.GalleryImage;
import com.moovpark.moovparkbackend.services.GalleryImageService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Gallery", description = "Quan ly anh gallery showcase tren landing page")
public class GalleryImageController {

    private final GalleryImageService galleryImageService;

    @Operation(summary = "[PUBLIC] Lay danh sach gallery images cua Partner (localized caption)")
    @GetMapping("/public/gallery-images/{partnerId}")
    public ResponseEntity<?> getPublicImages(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(galleryImageService.getPublicImages(partnerId, resolved));
    }

    /** @deprecated Use {@link #pageAdminImages}. */
    @Deprecated
    @Operation(summary = "[ADMIN-LEGACY] Lay tat ca gallery images")
    @GetMapping("/gallery-images/by-partner/{partnerId}/all")
    public ResponseEntity<?> getAdminImagesLegacy(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(galleryImageService.getAdminImages(partnerId));
    }

    @Operation(summary = "[ADMIN] Page gallery images + search caption")
    @GetMapping("/gallery-images/by-partner/{partnerId}")
    public ResponseEntity<?> pageAdminImages(
            @PathVariable Integer partnerId,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(galleryImageService.pageAdminImages(partnerId, search, pageable));
    }

    @Operation(summary = "[ADMIN] Tao gallery image moi")
    @PostMapping("/gallery-images")
    public ResponseEntity<?> createImage(@RequestBody GalleryImage image) {
        return ResponseEntity.ok(galleryImageService.createImage(image));
    }

    @Operation(summary = "[ADMIN] Cap nhat gallery image")
    @PutMapping("/gallery-images/{id}")
    public ResponseEntity<?> updateImage(@PathVariable Integer id, @RequestBody GalleryImage image) {
        return ResponseEntity.ok(galleryImageService.updateImage(id, image));
    }

    @Operation(summary = "[ADMIN] Xoa gallery image")
    @DeleteMapping("/gallery-images/{id}")
    public ResponseEntity<?> deleteImage(@PathVariable Integer id) {
        galleryImageService.deleteImage(id);
        return ResponseEntity.ok().build();
    }
}
