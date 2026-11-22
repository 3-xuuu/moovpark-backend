package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.TalentBannerResponses.AdminBanner;
import com.moovpark.moovparkbackend.dto.response.TalentBannerResponses.UploadedImage;
import com.moovpark.moovparkbackend.dto.response.TalentBannerResponses.UpsertBanner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.talent.TalentBannerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Quản lý banner quảng cáo ở hero talent. Dưới /api/admin/talent/** nên đã thuộc SYSTEM_ADMIN_ROUTES. */
@RestController
@RequestMapping("/api/admin/talent/banners")
@RequiredArgsConstructor
@Tag(name = "Admin Talent Banners", description = "Banner quảng cáo tuyển dụng ở trang chủ talent")
public class AdminTalentBannerController {

    private final TalentBannerService service;

    @GetMapping
    public ResponseEntity<List<AdminBanner>> list() {
        return ResponseEntity.ok(service.list());
    }

    @Operation(summary = "Tải ảnh banner (JPG, PNG, WebP; tối đa 3MB; nên 1200×900, tỉ lệ 4:3)")
    @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadedImage> uploadImage(@RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(new UploadedImage(service.uploadImage(file)));
    }

    @PostMapping
    public ResponseEntity<AdminBanner> create(@Valid @RequestBody UpsertBanner body, @AuthenticationPrincipal User admin) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body, admin.getId()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AdminBanner> update(@PathVariable Integer id, @Valid @RequestBody UpsertBanner body) {
        return ResponseEntity.ok(service.update(id, body));
    }

    @PatchMapping("/{id}/active")
    public ResponseEntity<AdminBanner> setActive(@PathVariable Integer id, @RequestParam boolean value) {
        return ResponseEntity.ok(service.setActive(id, value));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
