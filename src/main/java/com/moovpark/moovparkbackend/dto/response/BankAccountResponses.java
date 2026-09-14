package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho Bank Account CRUD (JSONB on Partner). */
public class BankAccountResponses {

    public record BankAccountDetail(
            /** Vị trí trong mảng GỐC — vẫn là khoá API. */
            int index,
            /** UUID ổn định (đợt B) — null với STK cũ chưa được ghi lại. */
            String id,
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
            LocalDateTime submittedAt,
            /** Diff approved → pending, để root biết chi nhánh đổi gì trước khi bấm Duyệt. */
            List<AccountChange> changes
    ) {}

    /** type: ADDED | REMOVED | MODIFIED. fields chỉ có ở MODIFIED. */
    public record AccountChange(
            String type,
            BankAccountDetail account,
            List<FieldChange> fields
    ) {}

    /** before/after đã là chuỗi hiển thị; QR chỉ báo "đổi ảnh", không đưa URL. */
    public record FieldChange(String field, String before, String after) {}
}
