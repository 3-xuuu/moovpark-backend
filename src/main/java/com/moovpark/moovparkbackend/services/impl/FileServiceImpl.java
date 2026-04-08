package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.FileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.UUID;

/**
 * FileService — Quản lý file upload/delete trên local disk.
 * WHY: .NET dùng wwwroot/ pattern, Java giữ tương thích nhưng centralize logic
 * thay vì mỗi service tự xử lý file riêng.
 */
@Service
@Slf4j
public class FileServiceImpl implements FileService {

    @Value("${app.upload.base-dir:wwwroot}")
    private String baseDir;

    @Override
    public String saveFile(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("File is empty or null");
        }

        try {
            Path uploadDir = Paths.get(baseDir, folder);
            if (!Files.exists(uploadDir)) {
                Files.createDirectories(uploadDir);
            }

            String ext = extractExtension(file.getOriginalFilename());
            String fileName = UUID.randomUUID() + ext;
            Path filePath = uploadDir.resolve(fileName);
            file.transferTo(filePath);

            // WHY: Trả relative URL (không có baseDir prefix) — tương thích .NET wwwroot pattern
            return "/" + folder + "/" + fileName;
        } catch (IOException e) {
            log.error("File upload failed for folder [{}]: {}", folder, e.getMessage());
            throw new BusinessException("File upload failed");
        }
    }

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif"
    );

    @Override
    public String saveImageFile(MultipartFile file, String folder, long maxSizeBytes) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Image file is required");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException("File size exceeds limit of " + (maxSizeBytes / 1024 / 1024) + "MB");
        }
        if (!ALLOWED_IMAGE_TYPES.contains(file.getContentType())) {
            throw new BusinessException("Only JPG, PNG, and GIF images are allowed");
        }
        return saveFile(file, folder);
    }

    @Override
    public void deleteFile(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return;

        try {
            String sanitized = relativePath.startsWith("/") ? relativePath.substring(1) : relativePath;
            Path path = Paths.get(baseDir, sanitized);
            Files.deleteIfExists(path);
        } catch (Exception e) {
            log.warn("Could not delete file [{}]: {}", relativePath, e.getMessage());
        }
    }

    private String extractExtension(String filename) {
        if (filename == null || !filename.contains(".")) return "";
        return filename.substring(filename.lastIndexOf('.'));
    }
}
