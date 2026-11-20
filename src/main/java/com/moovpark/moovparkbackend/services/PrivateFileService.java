package com.moovpark.moovparkbackend.services;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.PrivateFile;
import com.moovpark.moovparkbackend.repositories.PrivateFileRepository;
import com.moovpark.moovparkbackend.utils.UploadContentGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * TC-I-04: assignment/submission files are exposed through an authenticated backend
 * proxy URL, not the raw public GCS object URL. The token is unguessable and expires.
 */
@Service
@RequiredArgsConstructor
public class PrivateFileService {

    private final Storage storage;
    private final PrivateFileRepository files;

    @Value("${app.gcs.bucket-name}")
    private String bucket;

    public String save(MultipartFile file, String folder, Integer rootTenantId, int ttlDays) {
        if (file == null || file.isEmpty()) throw new BusinessException("File is empty.");
        if (file.getSize() > 20L * 1024 * 1024) throw new BusinessException("File exceeds 20MB.");
        String ext = extension(file.getOriginalFilename());
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (java.io.IOException e) {
            throw new BusinessException("Cannot read uploaded file.");
        }
        UploadContentGuard.assertSafe(bytes, ext);
        String objectName = folder + "/" + UUID.randomUUID() + ext;
        BlobInfo info = BlobInfo.newBuilder(BlobId.of(bucket, objectName))
                .setContentType(file.getContentType())
                .setCacheControl("private, no-store, max-age=0")
                .setContentDisposition("attachment")
                .build();
        storage.create(info, bytes);

        PrivateFile row = new PrivateFile();
        row.setToken(UUID.randomUUID());
        row.setObjectName(objectName);
        row.setRootTenantId(rootTenantId);
        row.setFileName(file.getOriginalFilename());
        row.setContentType(file.getContentType());
        row.setCreatedAt(LocalDateTime.now());
        row.setExpiresAt(LocalDateTime.now().plusDays(Math.max(1, ttlDays)));
        files.save(row);
        return "/api/files/private/" + row.getToken();
    }

    public PrivateFile load(UUID token) {
        PrivateFile row = files.findById(token)
                .orElseThrow(() -> new BusinessException("FILE_NOT_FOUND", "File not found or expired."));
        if (row.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException("FILE_EXPIRED", "This file link has expired.");
        }
        return row;
    }

    public byte[] bytes(PrivateFile row) {
        return storage.readAllBytes(BlobId.of(bucket, row.getObjectName()));
    }

    private static String extension(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot).toLowerCase().replaceAll("[^a-z0-9.]", "");
    }
}
