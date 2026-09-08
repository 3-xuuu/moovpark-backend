package com.moovpark.moovparkbackend.models.enums;

/**
 * Chủ thể nhận lương. Cột {@code staff_id} của payroll trỏ tới bảng nào là do
 * giá trị này quyết định — xem V20260908_01__payroll_teacher_subject.sql.
 */
public enum PayrollSubjectType {
    STAFF,   // staffs.id — nhân sự trung tâm (có/không có tài khoản)
    TEACHER  // teachers.id — giáo viên, cây tenant riêng qua teachers.root_tenant_id
}
