package com.moovpark.moovparkbackend.services.impl;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

/**
 * CloudinaryFileServiceImpl — Quản lý file (images/docs) trên Cloudinary.
 * WHY: Giải quyết vấn đề mất file khi deploy (Episodic storage).
 */
@Service
@Primary
@RequiredArgsConstructor
@Slf4j
public class CloudinaryFileServiceImpl implements FileService {

    private final Cloudinary cloudinary;

    private static final Set<String> ALLOWED_MEDIA_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp", "image/heic", "image/heif",
            "video/mp4", "video/webm", "video/ogg", "video/quicktime"
    );

    @Override
    public String saveFile(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("File is empty or null");
        }

        try {
            // WHY: Đảm bảo file công khai (public) để tránh lỗi 401 khi truy cập.
            Map<?, ?> uploadResult = cloudinary.uploader().upload(file.getBytes(),
                    ObjectUtils.asMap(
                            "folder", "moovpark/" + folder,
                            "resource_type", "auto",
                            "access_mode", "public",
                            "type", "upload"
                    ));
            
            return uploadResult.get("secure_url").toString();
        } catch (IOException e) {
            log.error("Cloudinary upload failed for folder [{}]: {}", folder, e.getMessage());
            throw new BusinessException("Cloudinary upload failed");
        }
    }

    @Override
    public String saveImageFile(MultipartFile file, String folder, long maxSizeBytes) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Image file is required");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException("File size exceeds limit of " + (maxSizeBytes / 1024 / 1024) + "MB");
        }
        if (!ALLOWED_MEDIA_TYPES.contains(file.getContentType())) {
            throw new BusinessException("Only JPG, PNG, GIF, WebP, HEIC images and MP4, WebM videos are allowed");
        }
        return saveFile(file, folder);
    }

    private static final Set<String> ALLOWED_DOCUMENT_TYPES = Set.of(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    @Override
    public String saveDocumentFile(MultipartFile file, String folder, long maxSizeBytes) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Document file is required");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException("File size exceeds limit of " + (maxSizeBytes / 1024 / 1024) + "MB");
        }
        if (!ALLOWED_DOCUMENT_TYPES.contains(file.getContentType())) {
            throw new BusinessException("Only PDF, DOC, DOCX documents are allowed");
        }
        return saveFile(file, folder);
    }

    @Override
    public void deleteFile(String path) {
        if (path == null || path.isBlank() || !path.contains("cloudinary")) return;

        try {
            // WHY: Public ID thường nằm cuối URL, trước phần mở rộng.
            // Ví dụ: https://res.cloudinary.com/.../moovpark/avatars/abc123.jpg
            // public_id = moovpark/avatars/abc123
            String publicId = extractPublicId(path);
            cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
            log.info("Deleted Cloudinary file: {}", publicId);
        } catch (Exception e) {
            log.warn("Could not delete Cloudinary file [{}]: {}", path, e.getMessage());
        }
    }

    private String extractPublicId(String url) {
        // Tách lấy phần sau "upload/" và bỏ phần mở rộng
        try {
            int uploadIndex = url.indexOf("upload/") + 7;
            // Bỏ qua phần version (v12345678/) nếu có
            String sub = url.substring(uploadIndex);
            if (sub.matches("^v[0-9]+/(.*)")) {
                sub = sub.substring(sub.indexOf("/") + 1);
            }
            return sub.substring(0, sub.lastIndexOf('.'));
        } catch (Exception e) {
            return "";
        }
    }
}
