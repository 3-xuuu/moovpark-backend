package com.moovpark.moovparkbackend.models;

import java.util.UUID;

/**
 * @param bankBin BIN 6 số (định danh NAPAS) — cần để sinh VietQR động qua
 *                VietQrService. Nullable: STK tạo TRƯỚC khi field này tồn tại
 *                (JSON column, thêm field không cần migration) chưa có giá trị
 *                — VietQrService tự trả null/không sinh QR động cho case này,
 *                KHÔNG suy đoán ngược từ bankName free-text.
 * @param id      Định danh ổn định (UUID) — COLLECTION_HUB_PLAN đợt B. Mảng JSON chỉ
 *                có index; xoá/sắp lại là index trượt, snapshot cũ không truy ngược được.
 *                Gán lúc save (STK cũ chưa có → gán ở lần ghi kế tiếp), snapshot chép
 *                theo. API vẫn nhận bankAccountIndex; đổi FE sang id là việc sau. Đặt
 *                cuối để các call site positional 6 tham số cũ vẫn compile.
 */
public record BankAccount(
        String bankAccountNumber,
        String bankName,
        String accountHolder,
        String qrCodeUrl,
        boolean active,
        String bankBin,
        String id
) {
    /** Compat: call site cũ chưa biết id (snapshot tự dựng, test) — id null. */
    public BankAccount(String bankAccountNumber, String bankName, String accountHolder, String qrCodeUrl,
                       boolean active, String bankBin) {
        this(bankAccountNumber, bankName, accountHolder, qrCodeUrl, active, bankBin, null);
    }

    public BankAccount withId(String newId) {
        return new BankAccount(bankAccountNumber, bankName, accountHolder, qrCodeUrl, active, bankBin, newId);
    }

    /** Đảm bảo có id — giữ id cũ nếu đã có. */
    public BankAccount ensureId() {
        return id != null && !id.isBlank() ? this : withId(UUID.randomUUID().toString());
    }
}
