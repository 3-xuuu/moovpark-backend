package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.AboutPage;
import com.moovpark.moovparkbackend.services.AboutPageService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "About Page", description = "Trang Về chúng tôi (block builder)")
public class AboutPageController {

    private final AboutPageService service;

    @Operation(summary = "[PUBLIC] Trang About (localized)")
    @GetMapping("/public/about/{partnerId}")
    public ResponseEntity<?> getPublic(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(service.getPublicPage(partnerId, resolved));
    }

    @Operation(summary = "[ADMIN] Lấy trang About của partner")
    @GetMapping("/about-page/by-partner/{partnerId}")
    public ResponseEntity<?> getAdmin(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(service.getAdminPage(partnerId));
    }

    @Operation(summary = "[ADMIN] Cập nhật trang About")
    @PutMapping("/about-page/{partnerId}")
    public ResponseEntity<?> update(@PathVariable Integer partnerId, @RequestBody AboutPage page) {
        return ResponseEntity.ok(service.updatePage(partnerId, page));
    }
}
