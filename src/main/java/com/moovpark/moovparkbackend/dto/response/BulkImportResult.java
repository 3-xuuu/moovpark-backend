package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Ket qua import hang loat tu Excel — DTO dung CHUNG cho moi luong import ngoai hoc vien
 * (cay hoc thuat Program/Course/Lesson, lop hoc, va cac luong bo sung sau nay).
 *
 * WHY 1 DTO dung chung thay vi moi luong 1 record rieng?
 *   -> FE chi can DUNG 1 component modal (tai template -> preview -> commit -> bao cao).
 *      Moi luong 1 shape rieng se ep FE nhan ban modal theo so luong tinh nang.
 *      Nhung gi khac nhau giua cac luong (loai thuc the tao ra) nam trong `breakdown`,
 *      khong nam trong shape.
 *
 * WHY tach `breakdown` khoi cac counter phang?
 *   -> Counter phang (created/linked/duplicates/errors) la thu FE luon hien o header
 *      bao cao, giong nhau moi luong. `breakdown` la chi tiet RIENG cua luong nhieu
 *      thuc the (vd academic: 3 chuong trinh + 12 khoa + 40 bai) — luong phang (lop hoc)
 *      tra ve list rong, FE tu an.
 *
 * WHY dung chung cho ca 2 pha preview/commit (co `committed`)?
 *   -> Giong {@link StudentImportResult}: preview va commit chay CUNG pipeline
 *      parse -> validate -> classify, chi khac buoc ghi DB. Cung shape -> FE render
 *      1 bang ket qua duy nhat; `committed` cho biet day la "se xay ra" hay "da xay ra".
 */
public record BulkImportResult(
        boolean committed,
        /** Dot A strict mode: commit bi tu choi vi con dong loi — KHONG ghi gi; rows = preview. */
        boolean rejected,
        String rejectedMessage,
        int totalRows,
        int created,      // so dong se tao / da tao ban ghi moi
        int linked,       // so dong khop ban ghi da co -> dung lai, khong tao trung
        int duplicates,   // so dong trung -> skip
        int errors,       // so dong loi -> skip
        List<KindCount> breakdown,
        List<RowResult> rows
) {

    /**
     * Trang thai phan loai 1 dong sau khi validate:
     *   - CREATE    : hop le, se/da tao ban ghi moi.
     *   - LINK      : ban ghi da ton tai -> dung lai lam cha cho dong sau (vd chuong trinh
     *                 da co, khoa hoc moi van gan vao duoc). KHONG ghi de du lieu cu.
     *   - DUPLICATE : trung ban ghi da co (hoac lap trong file) -> skip.
     *   - ERROR     : du lieu khong hop le -> skip.
     */
    public enum RowStatus { CREATE, LINK, DUPLICATE, ERROR }

    /**
     * So ban ghi tao ra theo tung loai thuc the.
     *
     * @param kind  ma loai thuc the (PROGRAM/COURSE/LESSON/CLASS) — FE map sang nhan i18n.
     * @param count so ban ghi se tao / da tao cua loai do.
     */
    public record KindCount(String kind, int count) {}

    /**
     * @param sheet     ten sheet chua dong (file nhieu sheet); null/rong voi file 1 sheet.
     * @param rowNumber so dong tren Excel (1-based, dong 1 = header) -> user doi chieu de sua.
     * @param kind      loai thuc the dong nay mo ta (PROGRAM/COURSE/LESSON/CLASS).
     * @param name      ten ban ghi (ten chuong trinh / tieu de khoa / tieu de bai / ten lop).
     * @param ref       tham chieu cha de user dinh vi (vd ten chuong trinh cua khoa hoc).
     * @param message   mo ta hanh dong hoac ly do loi.
     */
    public record RowResult(
            String sheet,
            int rowNumber,
            String kind,
            String name,
            String ref,
            RowStatus status,
            String message
    ) {}
}
