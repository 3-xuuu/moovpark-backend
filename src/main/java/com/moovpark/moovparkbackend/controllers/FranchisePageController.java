package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.FranchisePage;
import com.moovpark.moovparkbackend.services.FranchisePageService;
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
@Tag(name = "Franchise Page", description = "Trang giới thiệu cơ hội nhượng quyền")
public class FranchisePageController {

    private final FranchisePageService service;

    @Operation(summary = "[PUBLIC] Trang nhượng quyền (localized)")
    @GetMapping("/public/franchise/{partnerId}")
    public ResponseEntity<?> getPublic(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(service.getPublicPage(partnerId, resolved));
    }

    @Operation(summary = "[ADMIN] Lấy trang nhượng quyền của partner")
    @GetMapping("/franchise-page/by-partner/{partnerId}")
    public ResponseEntity<?> getAdmin(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(service.getAdminPage(partnerId));
    }

    @Operation(summary = "[ADMIN] Cập nhật trang nhượng quyền")
    @PutMapping("/franchise-page/{partnerId}")
    public ResponseEntity<?> update(@PathVariable Integer partnerId, @RequestBody FranchisePage page) {
        return ResponseEntity.ok(service.updatePage(partnerId, page));
    }
}
