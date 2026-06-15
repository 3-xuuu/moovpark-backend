package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.DeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Integer> {

    /** Mọi thiết bị của 1 user — dùng khi đẩy chuông gọi cho callee. */
    List<DeviceToken> findByUserId(Integer userId);

    /** Upsert: tìm theo token (UNIQUE) để cập nhật userId thay vì tạo trùng. */
    Optional<DeviceToken> findByToken(String token);
}
