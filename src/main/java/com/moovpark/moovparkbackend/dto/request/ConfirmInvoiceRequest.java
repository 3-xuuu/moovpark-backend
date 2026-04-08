package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * ConfirmInvoice — critical workflow.
 * File upload (payment proof) is handled separately as MultipartFile.
 */
public record ConfirmInvoiceRequest(
        @NotNull Integer registrationRequestId,
        BigDecimal amount,
        String note,
        Integer bankAccountIndex
) {}
