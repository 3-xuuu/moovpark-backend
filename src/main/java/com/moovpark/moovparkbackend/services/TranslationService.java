package com.moovpark.moovparkbackend.services;

import java.util.List;
import java.util.Map;

public interface TranslationService {
    String translateText(String text, String targetLanguage);
    Map<String, String> translateMultipleTexts(List<String> texts, String targetLanguage);

}
