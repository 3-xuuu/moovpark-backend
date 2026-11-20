package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại tenant của một {@code Partner}.
 *
 * <p>{@link #TALENT_LITE}: tổ chức tự đăng ký trên talent.moovpark.com để đăng tin tuyển, KHÔNG dùng MoovOS
 * (docs/TALENT_PLAN.md Phase 1). Không có tài khoản {@code users}, không vào được /admin hay /api/partner/**,
 * bị loại khỏi danh sách quản trị MoovOS.</p>
 */
public enum TenantKind {
    MOOVOS,
    TALENT_LITE
}
