package com.moovpark.moovparkbackend.utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.Map;

/**
 * JPA AttributeConverter — Map<String,String> ↔ JSON string.
 *
 * WHY can converter rieng?
 *   → Project luu i18n duoi dang TEXT chua JSON (PostgreSQL ho tro JSONB native
 *     nhung giu schema text-only de don gian + cross-DB). JPA mac dinh khong biet (de)serialize Map vao
 *     1 column. Converter nay dung Jackson lam cau noi.
 *
 * WHY autoApply = false?
 *   → Khong phai moi Map<String,String> trong domain deu can chuyen JSON. Apply
 *     thu cong tren tung field qua @Convert(converter = JsonMapConverter.class).
 *     Tranh ket loi cho cac Map dung trong logic transient.
 *
 * Format luu tru: {"vi":"Trung tâm Anh ngữ...", "en":"English center...", ...}
 */
@Converter(autoApply = false)
@Slf4j
public class JsonMapConverter implements AttributeConverter<Map<String, String>, String> {

    // ObjectMapper: thread-safe sau khi config xong → reuse 1 instance toan class
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, String>> MAP_TYPE = new TypeReference<>() {};

    @Override
    public String convertToDatabaseColumn(Map<String, String> attribute) {
        if (attribute == null || attribute.isEmpty()) return null;
        try {
            return MAPPER.writeValueAsString(attribute);
        } catch (Exception e) {
            log.error("JsonMapConverter serialize failed", e);
            return null;
        }
    }

    @Override
    public Map<String, String> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) return Collections.emptyMap();
        try {
            return MAPPER.readValue(dbData, MAP_TYPE);
        } catch (Exception e) {
            log.error("JsonMapConverter deserialize failed for value '{}'", dbData, e);
            return Collections.emptyMap();
        }
    }
}
