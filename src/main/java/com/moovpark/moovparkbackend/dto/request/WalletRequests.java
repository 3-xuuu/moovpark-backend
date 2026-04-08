package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Request DTOs cho Wallet module.
 */
public class WalletRequests {

    public record DepositRequest(
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.01", message = "Amount must be positive")
            BigDecimal amount,
            String description,
            String referenceId
    ) {}

    public record WithdrawRequest(
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.01", message = "Amount must be positive")
            BigDecimal amount,
            String description,
            String referenceId
    ) {}

    public record TransferRequest(
            @NotNull(message = "Recipient partner ID is required")
            Integer recipientPartnerId,
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.01", message = "Amount must be positive")
            BigDecimal amount,
            String description
    ) {}
}
