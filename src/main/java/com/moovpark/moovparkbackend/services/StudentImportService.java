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
     *
     * @param lang ngon ngu hien thi cua template (vi/en/zh/th/id/ms). Null/khong ho tro -> fallback vi.
     * @return mang byte cua workbook .xlsx.
     */
    byte[] buildTemplate(String lang);

    /**
     * Parse + validate file, tuy chon ghi DB.
     *
     * @param commit false = PREVIEW (dry-run, khong ghi); true = ghi that nhung dong hop le.
     * @param lang   ngon ngu cho message ket qua tung dong + loi nem ra. Null/khong ho tro -> fallback vi.
     * @param branchId "center nha" gan cho HS import (branch delegation P5). ROOT chon chi nhanh;
     *                 zone caller -> BE ep = zone (bo qua tham so). null = HS cap chuoi.
     * @return bao cao tong hop + chi tiet tung dong.
     */
    StudentImportResult importStudents(
            MultipartFile file,
            StudentAccessContext context,
            boolean commit,
            String lang,
            Integer branchId);
}
