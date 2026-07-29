package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.DeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Integer> {

    /** Mọi thiết bị của 1 user — dùng khi đẩy chuông gọi cho callee. */
    List<DeviceToken> findByUserId(Integer userId);

    /**
     * Upsert: tìm theo token (đáng lẽ UNIQUE) để cập nhật userId thay vì tạo trùng.
     * Trả List thay vì Optional vì dữ liệu cũ có thể còn trùng token (xem
     * V20260729_01__dedupe_device_tokens.sql) — code gọi phải tự xử lý >1 kết quả,
     * không dùng findOne/getSingleResult (ném NonUniqueResultException khi trùng).
     */
    List<DeviceToken> findAllByToken(String token);
}
