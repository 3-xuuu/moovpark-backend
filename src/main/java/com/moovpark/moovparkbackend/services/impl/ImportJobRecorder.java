package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.ImportJob;
import com.moovpark.moovparkbackend.models.enums.ImportJobKind;
import com.moovpark.moovparkbackend.repositories.ImportJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.security.MessageDigest;

/**
 * Ghi 1 dong import_jobs cho moi lan COMMIT / REJECTED (strict) — dung chung 3 luong
 * import (hoc vien / hoc thuat / lop). Preview khong ghi.
 *
 * <p>Loi ghi lich su KHONG duoc lam hong ket qua import that → nuot + log warn.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ImportJobRecorder {

    private final ImportJobRepository importJobRepository;

    public void record(Integer rootPartnerId, Integer actorUserId, ImportJobKind kind, MultipartFile file,
                       boolean strict, ImportJob.Status status,
                       int rowsTotal, int created, int linked, int duplicates, int errors) {
        try {
            importJobRepository.save(ImportJob.builder()
                    .rootPartnerId(rootPartnerId)
                    .actorUserId(actorUserId)
                    .kind(kind)
                    .fileName(file == null ? null : file.getOriginalFilename())
                    .fileSha256(sha256(file))
                    .mode(strict ? ImportJob.Mode.STRICT : ImportJob.Mode.LENIENT)
                    .status(status)
                    .rowsTotal(rowsTotal)
                    .createdCount(status == ImportJob.Status.COMMITTED ? created : 0)
                    .linkedCount(status == ImportJob.Status.COMMITTED ? linked : 0)
                    .duplicateCount(duplicates)
                    .errorCount(errors)
                    .build());
        } catch (RuntimeException e) {
            log.warn("import_jobs write failed: kind={} partner={} reason={}", kind, rootPartnerId, e.getMessage());
        }
    }

    static String sha256(MultipartFile file) {
        if (file == null) return null;
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(file.getBytes());
            StringBuilder sb = new StringBuilder(64);
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
