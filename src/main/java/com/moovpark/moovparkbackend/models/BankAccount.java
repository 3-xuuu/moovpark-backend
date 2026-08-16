package com.moovpark.moovparkbackend.models;

/**
 * @param bankBin BIN 6 số (định danh NAPAS) — cần để sinh VietQR động qua
 *                VietQrService. Nullable: STK tạo TRƯỚC khi field này tồn tại
 *                (JSON column, thêm field không cần migration) chưa có giá trị
 *                — VietQrService tự trả null/không sinh QR động cho case này,
 *                KHÔNG suy đoán ngược từ bankName free-text.
 */
public record BankAccount(
        String bankAccountNumber,
        String bankName,
        String accountHolder,
        String qrCodeUrl,
        boolean active,
        String bankBin
) {}
