package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Chốt chặn nội dung tệp tải lên (TC-I-02, TC-C-10): trước đây chỉ tin tên file và {@code Content-Type} do client khai,
 * nên tệp thực thi đổi đuôi {@code .jpg} hoặc trang HTML đổi đuôi {@code .pdf} đều được lưu lên kho công khai.
 *
 * <p>Ba lớp, đều xét theo NỘI DUNG chứ không theo lời khai: (1) chữ ký tệp thực thi/mã lệnh (PE "MZ", ELF, Mach-O,
 * shebang) bị từ chối với mọi đuôi; (2) nội dung mở đầu bằng thẻ HTML/script/PHP bị từ chối; (3) đuôi nguy hiểm bị
 * từ chối; (4) đuôi ảnh/PDF phải đúng chữ ký của chính định dạng đó.</p>
 */
public final class UploadContentGuard {

    private static final Set<String> BLOCKED_EXTENSIONS = Set.of(
            ".exe", ".dll", ".bat", ".cmd", ".com", ".scr", ".msi", ".sh", ".ps1", ".vbs", ".js", ".jar",
            ".php", ".html", ".htm", ".xhtml");

    /** Ảnh/PDF chứng từ chuyển khoản: quá 10 MB là chụp nhầm hoặc cố tình làm nặng hàng chờ duyệt. */
    public static final long MAX_PROOF_BYTES = 10L * 1024 * 1024;

    private UploadContentGuard() {
    }

    public static void assertProofSize(org.springframework.web.multipart.MultipartFile file) {
        if (file != null && file.getSize() > MAX_PROOF_BYTES) {
            throw new BusinessException("The attachment is too large. Maximum size is 10 MB.");
        }
    }

    /** @param ext phần đuôi gồm dấu chấm ({@code ".jpg"}), có thể rỗng. */
    public static void assertSafe(byte[] bytes, String ext) {
        String extension = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        if (BLOCKED_EXTENSIONS.contains(extension)) {
            throw reject();
        }
        if (isExecutable(bytes) || looksLikeMarkup(bytes)) {
            throw reject();
        }
        switch (extension) {
            case ".jpg", ".jpeg" -> require(startsWith(bytes, 0xFF, 0xD8, 0xFF));
            case ".png" -> require(startsWith(bytes, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A));
            case ".gif" -> require(startsWith(bytes, 'G', 'I', 'F', '8'));
            case ".webp" -> require(startsWith(bytes, 'R', 'I', 'F', 'F') && at(bytes, 8, 'W', 'E', 'B', 'P'));
            case ".pdf" -> require(containsWithin(bytes, "%PDF-", 1024));
            default -> { /* định dạng khác (doc, docx, xlsx, mp4...) chỉ chịu lớp 1-3 */ }
        }
    }

    private static boolean isExecutable(byte[] b) {
        return startsWith(b, 'M', 'Z')                                   // Windows PE
                || startsWith(b, 0x7F, 'E', 'L', 'F')                    // ELF
                || startsWith(b, 0xFE, 0xED, 0xFA, 0xCE) || startsWith(b, 0xFE, 0xED, 0xFA, 0xCF)
                || startsWith(b, 0xCE, 0xFA, 0xED, 0xFE) || startsWith(b, 0xCF, 0xFA, 0xED, 0xFE) // Mach-O
                || startsWith(b, '#', '!');                              // shebang
    }

    private static boolean looksLikeMarkup(byte[] b) {
        int len = Math.min(b.length, 512);
        String head = new String(b, 0, len, StandardCharsets.ISO_8859_1).stripLeading().toLowerCase(Locale.ROOT);
        if (head.startsWith("ï»¿")) head = head.substring(3).stripLeading(); // BOM UTF-8
        return head.startsWith("<!doctype html") || head.startsWith("<html") || head.startsWith("<script")
                || head.startsWith("<?php") || head.startsWith("<svg");
    }

    private static void require(boolean ok) {
        if (!ok) throw reject();
    }

    private static BusinessException reject() {
        return new BusinessException("UPLOAD_CONTENT_REJECTED", "This file type or content is not allowed.");
    }

    private static boolean startsWith(byte[] b, int... sig) {
        return at(b, 0, sig);
    }

    private static boolean at(byte[] b, int offset, int... sig) {
        if (b == null || b.length < offset + sig.length) return false;
        for (int i = 0; i < sig.length; i++) {
            if ((b[offset + i] & 0xFF) != sig[i]) return false;
        }
        return true;
    }

    private static boolean containsWithin(byte[] b, String needle, int window) {
        if (b == null) return false;
        String head = new String(b, 0, Math.min(b.length, window), StandardCharsets.ISO_8859_1);
        return head.contains(needle);
    }
}
