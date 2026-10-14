package com.moovpark.moovparkbackend.models.enums;

/** Kết quả hoàn thành khoá của một ghi danh (docs/VONG_DOI_HOC_VIEN_PLAN.md L4, §4.5). Cột riêng, không phải trạng thái ghi danh. */
public enum CompletionResult {
    /** Đủ điều kiện hoàn thành: chuyên cần đạt ngưỡng của policy (hoặc học vụ xác nhận). */
    COMPLETED,
    /** Học hết khoá nhưng chưa đạt điều kiện. */
    NOT_COMPLETED
}
