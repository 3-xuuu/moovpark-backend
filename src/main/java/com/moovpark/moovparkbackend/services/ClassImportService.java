package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import org.springframework.web.multipart.MultipartFile;

/**
 * Import hang loat LOP HOC tu file Excel 1 sheet.
 *
 * WHY tach khoi {@link AcademicImportService}?
 *   -> Lop hoc KHONG thuoc cay hoc thuat: no khong co quan he cha-con voi Chuong trinh/Khoa hoc,
 *      dedupe theo tieu chi khac (ten lop trong partner), quota khac (CLASS thay vi PROGRAM),
 *      va tham chieu sang Giao vien. Gop chung se tao 1 service lam 2 viec khong lien quan.
 *   -> Hai service van dung chung {@code ExcelImportSupport} + {@code AcademicImportI18n} +
 *      {@code BulkImportResult} nen khong sao chep ha tang.
 */
public interface ClassImportService {

    /**
     * Sinh file mau .xlsx (1 sheet du lieu + 1 sheet huong dan) cho user tai ve.
     *
     * @param lang ngon ngu template (vi/en/zh/th/id/ms). Null/khong ho tro -> fallback vi.
     */
    byte[] buildTemplate(String lang);

    /**
     * Parse + validate file, tuy chon ghi DB.
     *
     * @param partnerId partner so huu lop tao ra (zone da resolve o tang controller).
     * @param commit    false = PREVIEW (dry-run, khong ghi); true = ghi that nhung dong hop le.
     * @param lang      ngon ngu cho message ket qua tung dong + loi nem ra.
     */
    BulkImportResult importClasses(MultipartFile file, Integer partnerId, boolean commit, String lang);
}
