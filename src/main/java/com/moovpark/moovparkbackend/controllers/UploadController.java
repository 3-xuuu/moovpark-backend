package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
    @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadImage(@RequestPart("file") MultipartFile file) {
        String url = fileService.saveImageFile(file, "uploads", 10 * 1024 * 1024); // 10MB limit
        return ResponseEntity.ok(Map.of("url", url));
    }

    /**
     * Upload ảnh HOẶC video (gallery). saveImageFile đã whitelist cả video
     * (mp4/webm) — chỉ nới cap lên 50MB cho file video nặng hơn ảnh.
     */
    @Operation(summary = "Upload general media (image or video)")
    @PostMapping(value = "/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadMedia(@RequestPart("file") MultipartFile file) {
        String url = fileService.saveImageFile(file, "uploads", 50 * 1024 * 1024); // 50MB limit
        return ResponseEntity.ok(Map.of("url", url));
    }

    @Operation(summary = "Upload general document (PDF/DOC/DOCX)")
    @PostMapping(value = "/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadDocument(@RequestPart("file") MultipartFile file) {
        String url = fileService.saveDocumentFile(file, "uploads", 20 * 1024 * 1024); // 20MB limit
        return ResponseEntity.ok(Map.of("url", url));
    }

    /**
     * Đính kèm ảnh chat — folder RIÊNG ("chat") khỏi "uploads" (banner/gallery/showcase
     * website tenant). WHY tách: lifecycle policy (Nearline/Coldline/Archive theo tuổi
     * file) chỉ áp được cho tệp chat — ảnh website luôn "nóng" (site public gọi liên
     * tục), gộp chung sẽ đẩy nhầm ảnh website xuống tier lạnh → chậm + phí truy xuất.
     */
    @Operation(summary = "Upload chat image attachment")
    @PostMapping(value = "/chat-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadChatImage(@RequestPart("file") MultipartFile file) {
        String url = fileService.saveImageFile(file, "chat", 10 * 1024 * 1024); // 10MB limit
        return ResponseEntity.ok(Map.of("url", url));
    }

    /** Đính kèm tài liệu chat (PDF/DOC/DOCX) — cùng lý do tách folder như trên. */
    @Operation(summary = "Upload chat document attachment")
    @PostMapping(value = "/chat-document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadChatDocument(@RequestPart("file") MultipartFile file) {
        String url = fileService.saveDocumentFile(file, "chat", 20 * 1024 * 1024); // 20MB limit
        return ResponseEntity.ok(Map.of("url", url));
    }
}
