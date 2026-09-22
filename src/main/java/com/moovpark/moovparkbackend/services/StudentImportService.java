package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.StudentImportResult;
import org.springframework.web.multipart.MultipartFile;

/**
 * Import hoc vien + phu huynh tu Excel. 2 pha preview/commit dung chung 1 pipeline.
 */
public interface StudentImportService {

    /**
     * @param commit      false = xem truoc (khong ghi); true = ghi.
     * @param strict      true (mac dinh) = KHONG ghi gi neu con dong loi → ket qua {@code rejected=true}.
     *                    false = bo qua dong loi, ghi dong hop le (che do bo sung hang ngay).
     * @param actorUserId users.id cua nguoi thao tac — ghi vao import_jobs + account_activations.issued_by.
     */
    /**
     * @param canAssignClassViaImport ROLE-AUDIT P0-12 (Đợt D, 22/09/2026): false
     *        (RECEPTION/SALES) → cột Lớp trong file phải trống ở MỌI dòng, có điền
     *        thì từ chối cả file (xem {@code StudentImportServiceImpl.assertClassColumnAllowed}).
     *        true cho chủ trường/ACADEMIC — hành vi cũ, không đổi.
     */
    record Options(boolean commit, boolean strict, String lang, Integer branchId, Integer actorUserId,
                   boolean canAssignClassViaImport) {}

    byte[] buildTemplate(String lang);

    StudentImportResult importStudents(MultipartFile file, StudentAccessContext context, Options options);

    /**
     * File goc + 2 cot «Ket qua» / «Ly do», to mau dong loi/trung — user sua nhanh roi upload lai.
     * Chay preview ben trong, khong ghi DB.
     */
    byte[] buildAnnotatedFile(MultipartFile file, StudentAccessContext context, String lang, Integer branchId);
}
