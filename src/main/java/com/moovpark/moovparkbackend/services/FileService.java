package com.moovpark.moovparkbackend.services;

import org.springframework.web.multipart.MultipartFile;

public interface FileService {

    /** Saves a file to storage and returns the relative URL. */
    String saveFile(MultipartFile file, String folder);

    /**
     * Saves an image file with validation (max size, allowed content types).
     * WHY: .NET legacy validates 5MB + jpg/png/gif for avatar, cover, banner, certificate uploads.
     */
    String saveImageFile(MultipartFile file, String folder, long maxSizeBytes);

    /** Deletes a file given its relative path. */
    void deleteFile(String path);
}
