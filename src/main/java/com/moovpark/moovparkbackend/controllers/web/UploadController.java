package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.services.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;

/**
 * Controller for generic file uploads (used by Complex Showcase, Events, etc).
 */
@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
@Tag(name = "Upload", description = "Generic generic file upload endpoint")
public class UploadController {

    private final FileService fileService;

    @Operation(summary = "Upload general image")
    @PreAuthorize("isAuthenticated()") // Or specify role
    @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadImage(@RequestPart("file") MultipartFile file) {
        String url = fileService.saveImageFile(file, "uploads", 5 * 1024 * 1024); // 5MB limit
        return ResponseEntity.ok(Map.of("url", url));
    }
}
