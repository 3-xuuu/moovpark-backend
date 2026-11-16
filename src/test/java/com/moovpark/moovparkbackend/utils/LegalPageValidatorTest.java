package com.moovpark.moovparkbackend.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.LegalDoc;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;

class LegalPageValidatorTest {

    /** Body lạ như {"privacy":{"content":"xxx..."}} bị Jackson bỏ qua field, ra doc rỗng: phải từ chối, không lưu im lặng. */
    @Test
    void docWithOnlyUnknownFieldsIsRejected() throws Exception {
        Map<String, LegalDoc> pages = new ObjectMapper().configure(
                        com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .readValue("{\"privacy\":{\"content\":\"" + "x".repeat(50_000) + "\"}}",
                        new com.fasterxml.jackson.core.type.TypeReference<Map<String, LegalDoc>>() {});
        assertThrows(BusinessException.class, () -> LegalPageValidator.validate(pages));
    }

    @Test
    void oversizedTitleIsRejected() {
        LegalDoc doc = new LegalDoc();
        doc.setTitle("x".repeat(201));
        assertThrows(BusinessException.class, () -> LegalPageValidator.validate(Map.of("privacy", doc)));
    }
}
