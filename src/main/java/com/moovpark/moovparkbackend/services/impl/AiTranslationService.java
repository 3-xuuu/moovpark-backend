package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.TranslationItem;
import com.moovpark.moovparkbackend.services.TranslationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Gọi {@code POST /api/content/translate} của moovpark-ai-service.
 *
 * <p>WHY không bắt lỗi ở đây (Azure cũ nuốt lỗi rồi trả chữ gốc)? Trả chữ gốc làm job ghi "bản dịch" là chính bản gốc và
 * coi như đã dịch xong. Giờ lỗi nổi lên cho job, job đếm vào số lỗi và admin thấy rõ field nào chưa dịch.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiTranslationService implements TranslationService {

    private final AiServiceClient aiServiceClient;

    @Override
    public Map<String, String> translateBatch(String sourceLang, String targetLang, List<TranslationItem> items) {
        validate(sourceLang, targetLang, items);

        List<Map<String, Object>> texts = new ArrayList<>(items.size());
        for (TranslationItem item : items) {
            texts.add(Map.of("key", item.key(), "text", item.text(), "format", item.html() ? "html" : "text"));
        }
        JsonNode response = aiServiceClient.translateContent(Map.of(
                "source_language", sourceLang,
                "target_language", targetLang,
                "texts", texts));

        Set<String> asked = new HashSet<>();
        items.forEach(i -> asked.add(i.key()));
        Map<String, String> result = new HashMap<>();
        JsonNode translations = response == null ? null : response.get("translations");
        if (translations != null && translations.isArray()) {
            for (JsonNode node : translations) {
                String key = node.path("key").asText(null);
                String text = node.path("text").asText(null);
                // Chỉ nhận khoá mình đã hỏi và chữ không rỗng: ai-service lỡ trả thừa/rỗng cũng không ghi rác vào cột i18n.
                if (key != null && text != null && !text.isBlank() && asked.contains(key)) result.put(key, text);
            }
        }
        log.info("AI translate {}→{}: {}/{} items ok, model={}", sourceLang, targetLang, result.size(), items.size(),
                response == null ? "?" : response.path("meta").path("model").asText("?"));
        return result;
    }

    /** Vi phạm trần là lỗi lập trình của caller (job phải chia lượt trước), không phải lỗi dữ liệu: ném sớm cho dễ thấy. */
    private static void validate(String sourceLang, String targetLang, List<TranslationItem> items) {
        if (items == null || items.isEmpty()) throw new IllegalArgumentException("items must not be empty");
        if (sourceLang == null || targetLang == null || sourceLang.equals(targetLang)) {
            throw new IllegalArgumentException("source and target language must be set and differ");
        }
        if (items.size() > MAX_ITEMS_PER_BATCH) {
            throw new IllegalArgumentException("a batch holds at most " + MAX_ITEMS_PER_BATCH + " items");
        }
        int total = 0;
        Set<String> keys = new HashSet<>();
        for (TranslationItem item : items) {
            if (item.text() == null || item.text().isBlank()) throw new IllegalArgumentException("item text must not be blank");
            if (item.text().length() > MAX_ITEM_CHARS) throw new IllegalArgumentException("item over " + MAX_ITEM_CHARS + " chars");
            if (!keys.add(item.key())) throw new IllegalArgumentException("duplicate key " + item.key());
            total += item.text().length();
        }
        if (total > MAX_CHARS_PER_BATCH) throw new IllegalArgumentException("a batch holds at most " + MAX_CHARS_PER_BATCH + " chars");
    }
}
