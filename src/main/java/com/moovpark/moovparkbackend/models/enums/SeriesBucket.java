package com.moovpark.moovparkbackend.models.enums;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

/**
 * Độ chia trục thời gian của biểu đồ doanh thu (/api/partner/kpi/series).
 *
 * <p>{@code defaultCount} = số điểm mặc định khi client không truyền {@code count};
 * {@code maxCount} chặn quét vô hạn (day 366 ngày ~ 1 năm, year 20 năm). MONTH giữ
 * mặc định 12 và trần 24 để không đổi hành vi client cũ vốn gọi {@code months}.</p>
 */
public enum SeriesBucket {
    DAY(30, 366),
    WEEK(12, 104),
    MONTH(12, 24),
    QUARTER(8, 40),
    YEAR(5, 20);

    private final int defaultCount;
    private final int maxCount;

    SeriesBucket(int defaultCount, int maxCount) {
        this.defaultCount = defaultCount;
        this.maxCount = maxCount;
    }

    public int defaultCount() {
        return defaultCount;
    }

    /** Kẹp {@code count} vào [1, maxCount]; {@code null}/≤0 → mặc định của bucket. */
    public int clampCount(Integer count) {
        if (count == null || count <= 0) return defaultCount;
        return Math.min(count, maxCount);
    }

    /** Rỗng → MONTH (client cũ chỉ biết chuỗi tháng). */
    public static SeriesBucket parse(String raw) {
        if (raw == null || raw.isBlank()) return MONTH;
        try {
            return SeriesBucket.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid series bucket (expected DAY/WEEK/MONTH/QUARTER/YEAR): " + raw);
        }
    }
}
