package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.TenantStorageObject;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.TenantStorageObjectRepository;
import com.moovpark.moovparkbackend.services.ChatMembershipService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.storage.StorageUrlSigner;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import java.util.HashMap;
import java.util.Map;

/**
 * Controller for generic file uploads (used by Complex Showcase, Events, etc).
 */
@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SYSTEM_ADMIN','CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','HR','ACCOUNTANT')")
@Tag(name = "Upload", description = "Generic generic file upload endpoint")
public class UploadController {

    private final FileService fileService;
    private final PlanQuotaValidator planQuotaValidator;
    private final ChatMembershipService chatMembershipService;
    private final TenantStorageObjectRepository tenantStorageObjectRepository;
    private final StorageUrlSigner urlSigner;

    @Operation(summary = "Upload general image")
    @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadImage(
            @RequestPart("file") MultipartFile file, @AuthenticationPrincipal User user) {
        Integer rootTenantId = assertStorageQuota(user, file.getSize());
        String url = fileService.saveImageFile(file, "uploads", 10 * 1024 * 1024); // 10MB limit
        trackTenantUpload(rootTenantId, url, file.getSize(), "IMAGE");
        return ResponseEntity.ok(uploadBody(url));
    }

    /**
     * Upload ảnh HOẶC video (gallery). saveImageFile đã whitelist cả video
     * (mp4/webm) — chỉ nới cap lên 50MB cho file video nặng hơn ảnh.
     */
    @Operation(summary = "Upload general media (image or video)")
    @PostMapping(value = "/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadMedia(
            @RequestPart("file") MultipartFile file, @AuthenticationPrincipal User user) {
        Integer rootTenantId = assertStorageQuota(user, file.getSize());
        String url = fileService.saveImageFile(file, "uploads", 50 * 1024 * 1024); // 50MB limit
        trackTenantUpload(rootTenantId, url, file.getSize(), "MEDIA");
        return ResponseEntity.ok(uploadBody(url));
    }

    @Operation(summary = "Upload general document (PDF/DOC/DOCX)")
    @PostMapping(value = "/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadDocument(
            @RequestPart("file") MultipartFile file, @AuthenticationPrincipal User user) {
        Integer rootTenantId = assertStorageQuota(user, file.getSize());
        // TC-M-09: general documents are private; "url" is the canonical value to store, "signedUrl" opens it.
        String url = fileService.saveDocumentFile(file, "uploads/docs", 20 * 1024 * 1024); // 20MB limit
        trackTenantUpload(rootTenantId, url, file.getSize(), "DOCUMENT");
        return ResponseEntity.ok(uploadBody(url));
    }

    /**
     * Đính kèm ảnh chat — folder RIÊNG ("chat") khỏi "uploads" (banner/gallery/showcase
     * website tenant). WHY tách: lifecycle policy (Nearline/Coldline/Archive theo tuổi
     * file) chỉ áp được cho tệp chat — ảnh website luôn "nóng" (site public gọi liên
     * tục), gộp chung sẽ đẩy nhầm ảnh website xuống tier lạnh → chậm + phí truy xuất.
     *
     * WHY enforce quota (plan_limits.max_storage_mb) NGAY ĐÂY, không phải lúc soạn
     * tin: đường gửi chính là WebSocket — handler đó không có cách trả lỗi cho
     * client (không phải HTTP, client không parse ERROR frame), enforce ở đó sẽ
     * chặn tin nhắn TRONG IM LẶNG. Endpoint upload luôn là REST bất kể tin gửi qua
     * WS hay REST fallback, nên đây là điểm duy nhất vừa chặn được vừa báo lỗi
     * thật cho người dùng (mọi client đã có sẵn catch hiển thị ApiError.message).
     */
    @Operation(summary = "Upload chat image attachment")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','HR','ACCOUNTANT','TEACHER','PARENT')")
    @PostMapping(value = "/chat-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadChatImage(@RequestPart("file") MultipartFile file,
                                                               @RequestParam(required = false) Integer partnerId,
                                                               @AuthenticationPrincipal User user) {
        assertStorageQuota(user, file.getSize());
        String url = fileService.saveImageFile(file, "chat", 10 * 1024 * 1024); // 10MB limit
        return ResponseEntity.ok(Map.of("url", url, "sizeBytes", file.getSize()));
    }

    /** Đính kèm tài liệu chat (PDF/DOC/DOCX) — cùng lý do tách folder + enforce quota như trên. */
    @Operation(summary = "Upload chat document attachment")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','HR','ACCOUNTANT','TEACHER','PARENT')")
    @PostMapping(value = "/chat-document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadChatDocument(@RequestPart("file") MultipartFile file,
                                                                  @RequestParam(required = false) Integer partnerId,
                                                                  @AuthenticationPrincipal User user) {
        assertStorageQuota(user, file.getSize());
        String url = fileService.saveDocumentFile(file, "chat", 20 * 1024 * 1024); // 20MB limit
        return ResponseEntity.ok(Map.of("url", url, "sizeBytes", file.getSize()));
    }

    /**
     * TC-M-09: deletes one upload owned by the caller's tenant (object and storage ledger row).
     * {@code url} may be the stored URL or a signed one (the query string is ignored).
     * Only uploads tracked in tenant_storage_objects can be deleted here.
     */
    @Operation(summary = "Delete an uploaded file owned by the caller's tenant")
    @DeleteMapping
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<Void> deleteUpload(@RequestParam String url, @AuthenticationPrincipal User user) {
        if (user == null) {
            throw new ForbiddenException("Authentication is required to delete files.");
        }
        Integer rootTenantId = user.getRoles().contains(UserRole.SYSTEM_ADMIN)
                ? null : chatMembershipService.rootIdForUser(user.getId());
        if (rootTenantId == null) {
            throw new ForbiddenException("Your account is not assigned to a tenant.");
        }
        int query = url.indexOf('?');
        String stored = query < 0 ? url : url.substring(0, query);
        TenantStorageObject object = tenantStorageObjectRepository.findByFileUrl(stored)
                .orElseThrow(() -> new ResourceNotFoundException("Upload not found."));
        if (!object.getRootTenantId().equals(rootTenantId)) {
            throw new ForbiddenException("This file belongs to another tenant.");
        }
        fileService.deletePrivateFile(stored);
        return ResponseEntity.noContent().build();
    }

    /** "url" is what clients store; "signedUrl" (only for private files) is what the browser opens. */
    private Map<String, Object> uploadBody(String url) {
        Map<String, Object> body = new HashMap<>();
        body.put("url", url);
        String signed = urlSigner.sign(url);
        if (!url.equals(signed)) {
            body.put("signedUrl", signed);
        }
        return body;
    }

    private Integer assertStorageQuota(User user, long incomingBytes) {
        if (user == null) {
            throw new ForbiddenException("Authentication is required to upload files.");
        }
        // Academy/system assets are owned by the platform, not by a tenant. A
        // SYSTEM_ADMIN therefore has no tenant root to charge storage against.
        if (user.getRoles().contains(UserRole.SYSTEM_ADMIN)) {
            return null;
        }
        Integer rootTenantId = chatMembershipService.rootIdForUser(user.getId());
        if (rootTenantId == null) {
            throw new ForbiddenException("Your account is not assigned to a tenant.");
        }
        planQuotaValidator.assertCanStoreBytes(rootTenantId, incomingBytes, 0L);
        return rootTenantId;
    }

    private void trackTenantUpload(Integer rootTenantId, String url, long fileSize, String uploadKind) {
        if (rootTenantId == null) return;
        tenantStorageObjectRepository.save(TenantStorageObject.builder()
                .rootTenantId(rootTenantId)
                .fileUrl(url)
                .fileSizeBytes(fileSize)
                .uploadKind(uploadKind)
                .build());
    }
}
