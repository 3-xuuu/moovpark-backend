package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Parent;

/**
 * Tạo hộ tài khoản phụ huynh (User + Parent) cho các luồng KHÔNG có mật khẩu do
 * người dùng chọn: import Excel, convert lead. Tài khoản sinh ra CHƯA kích hoạt,
 * đi kèm mã kích hoạt ({@link AccountActivationService}).
 *
 * <p>Luồng admin tạo tay (staff gõ mật khẩu) KHÔNG đi qua đây — giữ nguyên.
 */
public interface ParentProvisioningService {

    /**
     * @param email      có thể null/blank → username = SĐT E.164, kênh kích hoạt CODE.
     * @param phone      bắt buộc khi không có email. Lưu dạng hiển thị nội địa.
     * @param country    ISO-2 của partner (chuẩn hoá SĐT).
     * @param issuedBy   users.id của staff thao tác (null nếu hệ thống).
     * @return Parent đã lưu (có id). Username đã được đảm bảo chưa bị chiếm.
     */
    Parent provision(String fullName, String phone, String email, String address,
                     int rootTenantId, String country, Integer issuedBy);

    /** Username sẽ dùng cho bộ (email, phone) — để caller check trùng trước khi tạo. */
    String usernameFor(String email, String phone, String country);
}
