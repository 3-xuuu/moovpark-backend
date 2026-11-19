package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.repositories.TenantStorageObjectRepository;
import lombok.RequiredArgsConstructor;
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
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FileServiceImpl implements FileService {

    private final TenantStorageObjectRepository tenantStorageObjectRepository;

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

    private static final Set<String> ALLOWED_MEDIA_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp", "image/heic", "image/heif",
            "video/mp4", "video/webm", "video/ogg", "video/quicktime"
    );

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
        assertMagicBytes(file);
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
        assertMagicBytes(file);
        return saveFile(file, folder);
    }

    /**
     * TC-I-02 / TC-M-09: the browser-supplied Content-Type and filename extension are
     * attacker-controlled. A Windows executable renamed .jpg or an HTML page renamed .pdf
     * must be rejected before it is stored and served back with a trusted type.
     */
    private static void assertMagicBytes(MultipartFile file) {
        String type = file.getContentType();
        byte[] head = new byte[32];
        int read;
        try (var in = file.getInputStream()) {
            read = in.read(head);
        } catch (IOException e) {
            throw new BusinessException("Cannot read uploaded file.");
        }
        if (read <= 0) throw new BusinessException("File is empty or null");
        boolean ok = switch (type == null ? "" : type) {
            case "image/jpeg" -> startsWith(head, read, 0xFF, 0xD8, 0xFF);
            case "image/png" -> startsWith(head, read, 0x89, 0x50, 0x4E, 0x47);
            case "image/gif" -> startsWith(head, read, 0x47, 0x49, 0x46, 0x38);
            case "image/webp" -> startsWith(head, read, 0x52, 0x49, 0x46, 0x46)
                    && containsAscii(head, read, "WEBP");
            case "image/heic", "image/heif", "video/mp4", "video/quicktime" ->
                    containsAscii(head, read, "ftyp");
            case "video/webm", "video/ogg" -> startsWith(head, read, 0x1A, 0x45, 0xDF, 0xA3);
            case "application/pdf" -> containsAscii(head, read, "%PDF");
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ->
                    startsWith(head, read, 0x50, 0x4B, 0x03, 0x04);
            case "application/msword" -> startsWith(head, read, 0xD0, 0xCF, 0x11, 0xE0);
            default -> true;
        };
        if (!ok) {
            throw new BusinessException("UPLOAD_CONTENT_REJECTED: file content does not match its declared type");
        }
    }

    private static boolean startsWith(byte[] data, int length, int... signature) {
        if (length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if ((data[i] & 0xFF) != signature[i]) return false;
        }
        return true;
    }

    private static boolean containsAscii(byte[] data, int length, String needle) {
        byte[] n = needle.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        outer:
        for (int i = 0; i + n.length <= length; i++) {
            for (int j = 0; j < n.length; j++) {
                if (data[i + j] != n[j]) continue outer;
            }
            return true;
        }
        return false;
    }

    @Override
    public void deleteFile(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return;

        try {
            String sanitized = relativePath.startsWith("/") ? relativePath.substring(1) : relativePath;
            Path path = Paths.get(baseDir, sanitized);
            Files.deleteIfExists(path);
            tenantStorageObjectRepository.deleteByFileUrl(relativePath);
        } catch (Exception e) {
            log.warn("Could not delete file [{}]: {}", relativePath, e.getMessage());
        }
    }

    @Override
    public void deletePrivateFile(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return;
        try {
            Path root = Paths.get(baseDir).toAbsolutePath().normalize();
            Path path = root.resolve(relativePath.replaceFirst("^/", "")).normalize();
            if (!path.startsWith(root)) throw new BusinessException("Invalid private file location.");
            Files.deleteIfExists(path);
            tenantStorageObjectRepository.deleteByFileUrl(relativePath);
        } catch (Exception e) {
            throw new BusinessException("Could not delete private file. Please retry.");
        }
    }

    private String extractExtension(String filename) {
        if (filename == null || !filename.contains(".")) return "";
        return filename.substring(filename.lastIndexOf('.'));
    }
}
