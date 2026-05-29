package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.StudentImportResult;
import org.springframework.web.multipart.MultipartFile;

/**
 * Import hoc vien hang loat tu file Excel (.xlsx).
 *
 * WHY tach service rieng (khong nhet vao StudentService)?
 *   -> SRP: StudentService lo CRUD don le. Import co concern rieng: parse file,
 *      validate theo dong, dedupe phu huynh theo email, bao cao loi tung dong.
 *      Tron vao se phinh StudentService va kho test.
 */
public interface StudentImportService {

    /**
     * Sinh file template .xlsx (header + dong vi du + sheet huong dan) cho user tai ve.
     * @return mang byte cua workbook .xlsx.
     */
    byte[] buildTemplate();

    /**
     * Parse + validate file, tuy chon ghi DB.
     *
     * @param commit false = PREVIEW (dry-run, khong ghi); true = ghi that nhung dong hop le.
     * @return bao cao tong hop + chi tiet tung dong.
     */
    StudentImportResult importStudents(MultipartFile file, Integer partnerId, boolean commit);
}
