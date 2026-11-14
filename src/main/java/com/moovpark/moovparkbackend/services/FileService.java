package com.moovpark.moovparkbackend.services;

import org.springframework.web.multipart.MultipartFile;

public interface FileService {

    /** Saves a file to storage and returns the relative URL. */
    String saveFile(MultipartFile file, String folder);

    /**
     * Saves an image file with validation (max size, allowed content types).
     * WHY: validates max size + jpg/png/gif for avatar, cover, banner, certificate uploads.
     *      Caller passes maxSizeBytes (hiện hệ thống dùng 10MB cho ảnh thường, 50MB cho banner/video).
     */
    String saveImageFile(MultipartFile file, String folder, long maxSizeBytes);

    /**
     * Saves a document file (PDF/DOC/DOCX) with validation (max size, allowed content types).
     * WHY: dùng cho tài liệu tải về như "Franchise Guide" — whitelist RIÊNG khỏi ảnh/video
     *      để không nới lỏng ALLOWED_MEDIA_TYPES của ảnh.
     */
    String saveDocumentFile(MultipartFile file, String folder, long maxSizeBytes);

    /** Deletes a file given its relative path. */
    void deleteFile(String path);

    /** Deletes an owned private file; storage failures must reach the caller. */
    void deletePrivateFile(String path);
}
