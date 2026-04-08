package com.moovpark.moovparkbackend.models;

/**
 * Value Object lưu dạng JSONB trong Partner.bankAccounts và Invoice.bankInfoSnapshot.
 * WHY: Thay thế bảng partner_bank_infos — cùng lifecycle với Partner, không cần query độc lập.
 */
public record BankAccount(
        String bankAccountNumber,
        String bankName,
        String accountHolder,
        String qrCodeUrl,
        boolean active
) {}
