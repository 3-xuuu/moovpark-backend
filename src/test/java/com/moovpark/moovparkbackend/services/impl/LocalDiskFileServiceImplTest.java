package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.TenantStorageObjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class LocalDiskFileServiceImplTest {

    @TempDir Path dir;

    private LocalDiskFileServiceImpl svc() {
        return new LocalDiskFileServiceImpl(mock(TenantStorageObjectRepository.class), dir.toString(), "http://localhost:18080/");
    }

    private static byte[] png() {
        return new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
    }

    @Test
    void savesImageAndReturnsResolvableUrl() throws Exception {
        var s = svc();
        String url = s.saveImageFile(new MockMultipartFile("f", "a.png", "image/png", png()), "attendance/photos", 1024);
        assertTrue(url.startsWith("http://localhost:18080/local-files/attendance/photos/"));
        assertTrue(url.endsWith(".png"));
        Path file = s.resolve(url);
        assertNotNull(file);
        assertArrayEquals(png(), Files.readAllBytes(file));
        s.deleteFile(url);
        assertFalse(Files.exists(file));
    }

    @Test
    void rejectsMismatchedContentAndOversize() {
        var s = svc();
        assertThrows(BusinessException.class, () ->
                s.saveImageFile(new MockMultipartFile("f", "a.png", "image/png", "<html>".getBytes()), "x", 1024));
        assertThrows(BusinessException.class, () ->
                s.saveImageFile(new MockMultipartFile("f", "a.png", "image/png", png()), "x", 4));
    }

    @Test
    void foreignOrEscapingUrlsAreNotResolved() {
        var s = svc();
        assertNull(s.resolve("https://cdn.moovpark.com/x/y.png"));
        assertNull(s.resolve("http://localhost:18080/local-files/../etc/passwd"));
    }
}
