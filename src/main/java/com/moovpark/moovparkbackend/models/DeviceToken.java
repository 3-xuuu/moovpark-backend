package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * DeviceToken — token push của 1 thiết bị, phục vụ "chuông gọi" khi app TẮT.
 *
 * <p>WHY tách khỏi OneSignal: chuông full-screen killed-state cần FCM data
 * (Android) + APNs VoIP/PushKit (iOS) — OneSignal không gửi được VoIP. BE tự đẩy
 * 2 kênh này tới đúng thiết bị của callee dựa trên bảng đây.</p>
 *
 * <p>1 user nhiều thiết bị → nhiều dòng; {@code token} UNIQUE để register
 * idempotent (re-register chỉ cập nhật {@code userId}).</p>
 */
@Entity
@Table(name = "device_tokens")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceToken extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    /** ANDROID | IOS */
    @Column(name = "platform", nullable = false, length = 16)
    private String platform;

    /** FCM (Android) | VOIP (iOS PushKit). */
    @Column(name = "token_type", nullable = false, length = 8)
    private String tokenType;

    @Column(name = "token", nullable = false, length = 512)
    private String token;
}
