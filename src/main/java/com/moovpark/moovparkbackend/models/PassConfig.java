package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PassConfigType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Value Object lưu dạng JSONB trong Partner.passConfigs.
 * WHY: Thay thế bảng center_key_configs — mỗi Partner chỉ có tối đa 3 config (Entry/Day/Session),
 * không cần bảng riêng.
 */
public record PassConfig(
        PassConfigType passType,
        BigDecimal price,
        String currencyCode,
        Integer defaultUsageCount,
        BigDecimal pricePerEntry,
        Integer durationDays,
        BigDecimal pricePerDay,
        Integer defaultSessions,
        BigDecimal pricePerSession,
        LocalDateTime effectiveFrom,
        LocalDateTime effectiveTo
) {}
