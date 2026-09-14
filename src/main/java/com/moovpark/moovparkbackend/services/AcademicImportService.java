package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import org.springframework.web.multipart.MultipartFile;

/**
 * Import cay hoc thuat (chuong trinh → khoa → bai) tu Excel 3 sheet.
 */
public interface AcademicImportService {

    byte[] buildTemplate(String lang);

    /** Pipeline goc (LENIENT: bo qua dong loi, ghi dong hop le). Khong ghi import_jobs. */
    BulkImportResult importAcademic(MultipartFile file, Integer partnerId, boolean commit, String lang);

    /**
     * Dot A: strict (mac dinh) = con dong loi → KHONG ghi gi, tra {@code rejected=true};
     * lenient = nhu {@link #importAcademic}. Ca 2 deu ghi import_jobs khi commit.
     */
    BulkImportResult importAcademic(MultipartFile file, Integer partnerId, ImportOptions options);

    /** File goc + cot Ket qua/Ly do tren tung sheet, to mau dong loi. Khong ghi DB. */
    byte[] buildAnnotatedFile(MultipartFile file, Integer partnerId, String lang);
}
