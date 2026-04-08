package com.moovpark.moovparkbackend.dto.response;

/** Response DTOs cho Bank Account CRUD (JSONB on Partner). */
public class BankAccountResponses {

    public record BankAccountDetail(
            int index,
            String bankAccountNumber,
            String bankName,
            String accountHolder,
            String qrCodeUrl,
            boolean active
    ) {}
}
