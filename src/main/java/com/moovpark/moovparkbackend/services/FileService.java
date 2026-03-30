package com.moovpark.moovparkbackend.services;

import org.springframework.web.multipart.MultipartFile;

public interface FileService {
    /**
     * Saves a file to storage and returns the relative path or URL.
     */
    String saveFile(MultipartFile file, String folder);
    
    /**
     * Deletes a file given its path.
     */
    void deleteFile(String path);
}
