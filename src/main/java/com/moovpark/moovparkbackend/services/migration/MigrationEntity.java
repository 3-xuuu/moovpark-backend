package com.moovpark.moovparkbackend.services.migration;

/**
 * Thực thể MoovOS mà Migration Center tạo ra. Thứ tự khai báo = thứ tự chạy (phụ thuộc):
 * giáo viên → lớp → phụ huynh/học viên (+ xếp lớp, công nợ, gói buổi) → lead.
 * LOCATION không phải thực thể tạo ra — chỉ là ngữ cảnh (map cơ sở → zone).
 */
public enum MigrationEntity {
    TEACHER, CLASS, PARENT, STUDENT, ENROLLMENT, BALANCE, CREDITS, LEAD, LOCATION
}
