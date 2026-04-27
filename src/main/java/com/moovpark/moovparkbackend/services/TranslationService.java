package com.moovpark.moovparkbackend.services;

import java.util.List;
import java.util.Map;

public interface TranslationService {
    String translateText(String text, String targetLanguage);

    Map<String, String> translateMultipleTexts(List<String> texts, String targetLanguage);

    /**
     * Dich 1 doan text sang nhieu lang trong 1 API call (Azure ho tro multi-target).
     *
     * @param text     noi dung nguon
     * @param fromLang lang code nguon (vd: "vi"). Neu null → Azure tu detect.
     * @param toLangs  danh sach lang code dich (vd: ["en","zh","th","id","ms"])
     * @return Map<lang, translatedText> — chi chua cac lang dich thanh cong.
     *         Empty map neu text rong hoac toan bo translate fail.
     */
    Map<String, String> translateToMany(String text, String fromLang, List<String> toLangs);
}
