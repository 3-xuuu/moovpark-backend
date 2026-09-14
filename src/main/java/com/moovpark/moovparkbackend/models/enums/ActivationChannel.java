package com.moovpark.moovparkbackend.models.enums;

/**
 * Kênh giao mã kích hoạt tài khoản (account_activations.channel).
 *   EMAIL: gửi link 1 lần qua email — khi tài khoản có email.
 *   CODE : mã 8 ký tự in ra, staff giao tay/Zalo thủ công — khi KHÔNG có email
 *          (chưa có hạ tầng SMS/ZNS). Người dùng nhập SĐT + mã ở app.
 */
public enum ActivationChannel { EMAIL, CODE }
