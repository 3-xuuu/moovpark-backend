package com.moovpark.moovparkbackend.services;

import java.util.List;
import java.util.Map;

/**
 * Dịch nội dung tenant bằng AI (moovpark-ai-service), thay Azure Translator.
 *
 * <p>Chỉ có MỘT thao tác: dịch một lượt ô chữ sang MỘT ngôn ngữ. Việc chia lượt, ghi kết quả vào các cột {@code *_i18n},
 * theo dõi tiến độ thuộc về job dịch ({@code TranslationJobRunner}); service này không biết gì về entity.</p>
 */
public interface TranslationService {

    /** Trần mỗi lượt do ai-service quy định (xem POST /api/content/translate): quá là 400. */
    int MAX_ITEMS_PER_BATCH = 40;
    /** Tổng ký tự mỗi lượt. ai-service nhận tới 60.000 nhưng lượt dài chạm hạn 60s; 20.000 chừa dư cho chữ Thái/Trung. */
    int MAX_CHARS_PER_BATCH = 20_000;
    /** Một ô dài hơn mức này ai-service từ chối (400). Job đếm ô đó là hỏng thay vì gửi. */
    int MAX_ITEM_CHARS = 20_000;

    /**
     * @param sourceLang ngôn ngữ nguồn (một trong 8 mã moovOS)
     * @param targetLang ngôn ngữ đích, khác nguồn
     * @param items      1..{@value #MAX_ITEMS_PER_BATCH} ô, tổng không quá {@value #MAX_CHARS_PER_BATCH} ký tự
     * @return khoá → bản dịch, CHỈ gồm ô dịch được; ô vắng mặt là hỏng (caller tính vào số lỗi)
     * @throws com.moovpark.moovparkbackend.exceptions.AiServiceException khi ai-service sập/quá hạn (cả lượt hỏng)
     */
    Map<String, String> translateBatch(String sourceLang, String targetLang, List<TranslationItem> items);
}
