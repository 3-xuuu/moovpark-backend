package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho Bank Account CRUD (JSONB on Partner). */
public class BankAccountResponses {

    public record BankAccountDetail(
            int index,
            String bankAccountNumber,
            String bankName,
            String accountHolder,
            String qrCodeUrl,
            boolean active,
            String bankBin
    ) {}

    public record PendingBankAccountChange(
            Integer branchId,
            String branchName,
            List<BankAccountDetail> accounts,
            LocalDateTime submittedAt
    ) {}
}
