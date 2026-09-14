package com.moovpark.moovparkbackend.services;

/**
 * Bắn TRONG transaction tạo tài khoản phụ huynh; listener gửi mail AFTER_COMMIT.
 * Mang mã thô vì DB chỉ giữ hash — nếu tx rollback, mail không gửi, mã chết cùng tx.
 */
public record ParentActivationIssuedEvent(Integer userId, String email, String fullName, String rawCode) {}
