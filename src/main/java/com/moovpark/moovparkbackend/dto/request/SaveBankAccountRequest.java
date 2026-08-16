package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Save (create/update) bank account in Partner's JSONB array.
 * QR code image file is handled separately as MultipartFile.
 */
public record SaveBankAccountRequest(
        Integer index,
        @NotBlank(message = "Bank account number is required.") String bankAccountNumber,
        @NotBlank(message = "Bank name is required.") String bankName,
        @NotBlank(message = "Account holder is required.") String accountHolder,
        boolean active,
        /** BIN ngân hàng (từ dropdown VN_BANKS) — optional, dùng để sinh VietQR động. */
        String bankBin
) {}
