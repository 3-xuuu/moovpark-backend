package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * ConfirmInvoice — critical workflow.
 * File upload (payment proof) is handled separately as MultipartFile.
 */
public record ConfirmInvoiceRequest(
        @NotNull Integer registrationRequestId,
        BigDecimal amount,
        String note,
        Integer bankAccountIndex,
        /**
         * Số buổi HS này thực mua — linh hoạt theo từng đơn (vd lớp 20 buổi
         * nhưng HS chỉ học 4). Optional: null → BE tự resolve theo lớp
         * (class.numberOfSessions → đếm schedule → config → 10).
         */
        @Positive Integer sessions,

        /**
         * Xuất hóa đơn VAT (MVP — chỉ lưu yêu cầu + pháp nhân). Khi
         * invoiceRequested=true thì company/tax/email nên có (FE validate).
         */
        Boolean invoiceRequested,
        String companyName,
        String taxCode,
        String invoiceAddress,
        String invoiceEmail
) {}
