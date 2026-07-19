package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import org.springframework.web.multipart.MultipartFile;

/**
 * Import hang loat CAY HOC THUAT tu 1 file Excel: Chuong trinh -> Khoa hoc -> Bai hoc.
 *
 * WHY tach service rieng (khong nhet vao AcademicService)?
 *   -> SRP: AcademicService lo CRUD tung ban ghi. Import co concern rieng: doc file nhieu
 *      sheet, noi cac sheet voi nhau bang TEN, gop nhieu dong thanh 1 bai hoc, bao cao loi
 *      theo tung dong. Tron vao se phinh AcademicService va kho test.
 *
 * WHY 3 sheet trong 1 file (khong phai 3 file rieng)?
 *   -> Trung tam nhap lieu theo CAY: mo chuong trinh moi keo theo khoa va bai. Bat ho upload
 *      3 lan theo dung thu tu la moi cho sai. Mot file -> he thong tu xu ly dung thu tu.
 */
public interface AcademicImportService {

    /**
     * Sinh file mau .xlsx (3 sheet du lieu + 1 sheet huong dan) cho user tai ve.
     *
     * @param lang ngon ngu template (vi/en/zh/th/id/ms). Null/khong ho tro -> fallback vi.
     */
    byte[] buildTemplate(String lang);

    /**
     * Parse + validate file, tuy chon ghi DB.
     *
     * @param partnerId partner so huu du lieu tao ra (da zone-scoped o tang controller/FE).
     * @param commit    false = PREVIEW (dry-run, khong ghi); true = ghi that nhung dong hop le.
     * @param lang      ngon ngu cho message ket qua tung dong + loi nem ra.
     */
    BulkImportResult importAcademic(MultipartFile file, Integer partnerId, boolean commit, String lang);
}
