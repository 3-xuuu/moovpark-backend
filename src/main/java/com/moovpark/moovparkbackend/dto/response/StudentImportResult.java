package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Ket qua import Excel hoc vien — DTO dung CHUNG cho ca 2 pha:
 *   - PREVIEW (commit=false): dry-run, KHONG ghi DB, tra ve nhung gi "se xay ra".
 *   - COMMIT  (commit=true):  ghi that, tra ve nhung gi "da xay ra".
 *
 * WHY 1 DTO cho ca 2 pha?
 *   -> Preview va commit chay CUNG pipeline parse + validate, chi khac buoc ghi DB.
 *      Tra ve cung cau truc giup FE render 1 bang ket qua dong nhat; flag `committed`
 *      cho FE biet day la "xem truoc" hay "da ghi".
 *
 * WHY tach so lieu tong hop (counters) ra khoi list rows?
 *   -> FE hien header tong quan ("12 tao moi / 5 link / 2 trung / 1 loi") ma khong
 *      phai duyet lai mang rows. Rows chi can khi user muon xem chi tiet tung dong.
 *
 * `rejected` (dot A — strict mode): user bam commit voi "chi ghi khi 100% hop le" ma
 *   van con dong loi → KHONG ghi gi, tra ve preview + rejected=true + rejectedMessage
 *   de FE bao ro. committed luon false khi rejected.
 */
public record StudentImportResult(
        boolean committed,
        boolean rejected,
        String rejectedMessage,
        int totalRows,
        int toCreateParent,   // so dong se tao phu huynh moi
        int toLinkParent,     // so dong link vao phu huynh da co (theo SDT/email)
        int duplicates,       // so dong trung hoc vien -> skip
        int errors,           // so dong loi -> skip
        int imported,         // so HS thuc su duoc ghi (chi co nghia khi committed=true)
        int enrolled,         // so HS duoc xep lop (cot Lop) — chi co nghia khi committed=true
        List<RowResult> rows,
        QuotaNotice quota     // null neu khong co dong nao bi chan boi han muc goi
) {
    /** Dong bi chan vi het han muc hoc vien cua goi: ten goi, han muc, so cho con lai LUC BAT DAU file, so dong bi chan. */
    public record QuotaNotice(String planName, int limit, int slotsLeft, int blockedRows) {}

    /**
     * Trang thai phan loai 1 dong sau khi validate:
     *   - CREATE    : hop le, se/đa tao phu huynh moi + hoc vien.
     *   - LINK      : hop le, phu huynh da ton tai (match SDT/email) -> link hoc vien.
     *   - DUPLICATE : trung hoc vien (cung ten + ngay sinh + phu huynh) -> skip.
     *   - ERROR     : du lieu khong hop le -> skip.
     */
    public enum RowStatus { CREATE, LINK, DUPLICATE, ERROR }

    /**
     * @param rowNumber so dong tren file Excel (1-based, dong 1 = header) -> user doi chieu de sua.
     * @param message   mo ta hanh dong (vd "Link vao PH co san") hoac ly do loi (vd "Email khong hop le").
     */
    public record RowResult(
            int rowNumber,
            String studentName,
            String parentEmail,
            String parentPhone,
            String className,
            RowStatus status,
            String message
    ) {}
}
