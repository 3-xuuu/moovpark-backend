package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import org.springframework.web.multipart.MultipartFile;

/**
 * Import lop hoc tu Excel 1 sheet.
 */
public interface ClassImportService {

    byte[] buildTemplate(String lang);

    /** Pipeline goc (LENIENT). Khong ghi import_jobs. */
    BulkImportResult importClasses(MultipartFile file, Integer partnerId, boolean commit, String lang);

    /** Dot A: strict/lenient + ghi import_jobs. Xem {@link AcademicImportService#importAcademic(MultipartFile, Integer, ImportOptions)}. */
    BulkImportResult importClasses(MultipartFile file, Integer partnerId, ImportOptions options);

    byte[] buildAnnotatedFile(MultipartFile file, Integer partnerId, String lang);
}
