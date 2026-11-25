package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.TenantStorageObjectRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.utils.UploadContentGuard;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

/**
 * LOCAL QA ONLY (app.file-service.mode=local): stores uploads on local disk instead of GCS and
 * returns absolute URLs served by the backend itself under /local-files/** (see LocalFilesWebConfig).
 * Default mode stays GCS, so production behaviour is unchanged.
 */
@Service
@Primary
@Slf4j
@ConditionalOnProperty(name = "app.file-service.mode", havingValue = "local")
public class LocalDiskFileServiceImpl implements FileService {

    static final String URL_SEGMENT = "/local-files/";

    private static final Set<String> MEDIA = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp", "image/heic", "image/heif",
            "image/avif", "image/bmp", "image/tiff",
            "video/mp4", "video/webm", "video/ogg", "video/quicktime");
    private static final Set<String> DOCS = Set.of(
            "application/pdf", "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private final TenantStorageObjectRepository tenantStorageObjectRepository;
    private final Path root;
    private final String baseUrl;

    public LocalDiskFileServiceImpl(TenantStorageObjectRepository tenantStorageObjectRepository,
                                    @Value("${app.file-service.local-dir:build/local-files}") String dir,
                                    @Value("${app.file-service.public-base-url:${app.backend.public-base-url:http://localhost:8080}}") String publicBaseUrl) {
        this.tenantStorageObjectRepository = tenantStorageObjectRepository;
        this.root = Path.of(dir).toAbsolutePath().normalize();
        this.baseUrl = publicBaseUrl.replaceAll("/+$", "") + URL_SEGMENT;
    }

    public Path root() {
        return root;
    }

    @Override
    public String saveFile(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) throw new BusinessException("File is empty or null");
        try {
            return store(file.getBytes(), folder, extOf(file.getOriginalFilename()));
        } catch (IOException e) {
            throw new BusinessException("File upload failed");
        }
    }

    @Override
    public String saveImageFile(MultipartFile file, String folder, long maxSizeBytes) {
        if (file == null || file.isEmpty()) throw new BusinessException("Image file is required");
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException("File size exceeds limit of " + (maxSizeBytes / 1024 / 1024) + "MB");
        }
        if (!MEDIA.contains(file.getContentType())) {
            throw new BusinessException("Only JPG, PNG, GIF, WebP, HEIC images and MP4, WebM videos are allowed");
        }
        FileServiceImpl.assertMagicBytes(file);
        return saveFile(file, folder);
    }

    @Override
    public String saveDocumentFile(MultipartFile file, String folder, long maxSizeBytes) {
        if (file == null || file.isEmpty()) throw new BusinessException("Document file is required");
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException("File size exceeds limit of " + (maxSizeBytes / 1024 / 1024) + "MB");
        }
        if (!DOCS.contains(file.getContentType())) {
            throw new BusinessException("Only PDF, DOC, DOCX documents are allowed");
        }
        FileServiceImpl.assertMagicBytes(file);
        return saveFile(file, folder);
    }

    @Override
    public void deleteFile(String url) {
        if (url == null || url.isBlank()) return;
        try {
            Path p = resolve(url);
            if (p != null) Files.deleteIfExists(p);
            tenantStorageObjectRepository.deleteByFileUrl(url);
        } catch (Exception e) {
            log.warn("Could not delete local file [{}]: {}", url, e.getMessage());
        }
    }

    @Override
    public void deletePrivateFile(String url) {
        if (url == null || url.isBlank()) return;
        Path p = resolve(url);
        if (p == null) throw new BusinessException("Unrecognized private file location.");
        try {
            Files.deleteIfExists(p);
            tenantStorageObjectRepository.deleteByFileUrl(url);
        } catch (IOException e) {
            throw new BusinessException("Could not delete private file. Please retry.");
        }
    }

    private String store(byte[] bytes, String folder, String ext) throws IOException {
        UploadContentGuard.assertSafe(bytes, ext);
        String name = UUID.randomUUID() + ext;
        String rel = (folder == null ? "" : folder.replaceAll("^/+|/+$", "")) + "/" + name;
        Path target = root.resolve(rel).normalize();
        if (!target.startsWith(root)) throw new BusinessException("Invalid folder");
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
        return baseUrl + rel;
    }

    /** Maps a stored URL back to a file inside root, or null if foreign/escaping. */
    Path resolve(String url) {
        if (!url.startsWith(baseUrl) || url.contains("..") || url.contains("?") || url.contains("\\")) return null;
        Path p = root.resolve(url.substring(baseUrl.length())).normalize();
        return p.startsWith(root) ? p : null;
    }

    private static String extOf(String filename) {
        if (filename == null || !filename.contains(".")) return "";
        return filename.substring(filename.lastIndexOf('.')).toLowerCase();
    }
}
