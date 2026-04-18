package com.moovpark.moovparkbackend.models.enums;

/**
 * Mô hình Complex — quyết định template frontend hiển thị.
 *
 * WHY 3 tier cố định (không configurable dynamic)?
 * -> Đây là business model định sẵn của MoovPark Holdings, gắn với concept
 *    bất động sản + service level. FE hard-code 3 template tương ứng để
 *    đảm bảo brand consistency — admin không được tự tạo "mô hình lai".
 */
public enum ComplexModel {
    /** 500-800m² — Community Hub, residential zones. Default cho data cũ. */
    STANDARD,

    /** 1000m²+ — Destination Ecosystem, Tier-1 malls. Outdoor adventure theme. */
    FLAGSHIP,

    /** Hospitality Model — 4-5 star hotels & resorts. Concierge-style booking. */
    RESORT
}
