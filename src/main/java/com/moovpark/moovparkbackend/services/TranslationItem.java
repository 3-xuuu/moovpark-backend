package com.moovpark.moovparkbackend.services;

/**
 * Một ô chữ cần dịch trong một lượt gửi ai-service.
 *
 * @param key  khoá do caller đặt, ai-service trả bản dịch theo đúng khoá này (không bao giờ đổi)
 * @param text chữ nguồn, không rỗng
 * @param html true nếu {@code text} là đoạn HTML: ai-service giữ nguyên thẻ và chỉ dịch chữ
 */
public record TranslationItem(String key, String text, boolean html) {}
