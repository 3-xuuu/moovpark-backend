package com.moovpark.moovparkbackend.models;

public record BankAccount(
        String bankAccountNumber,
        String bankName,
        String accountHolder,
        String qrCodeUrl,
        boolean active
) {}
