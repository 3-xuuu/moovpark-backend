package com.moovpark.moovparkbackend.models.enums;

/** Loại dòng trong bảng lương tháng. */
public enum PayrollItemType {
    BASE,        // Lương cứng — sinh tự động khi generate kỳ, snapshot từ StaffCompensation
    ALLOWANCE,   // Phụ cấp — nhập tay
    COMMISSION,  // Hoa hồng — P2 sinh tự động từ revenue_ledger/lead WON
    BONUS,       // Thưởng (KPI tự động hoặc tay)
    DEDUCTION,   // Khoản trừ (BHXH/thuế/tạm ứng...) — nhập tay, hệ thống không tự tính luật
    ADJUSTMENT   // Điều chỉnh đối ứng cho kỳ đã khoá — KHÔNG sửa dòng cũ
}
