package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.services.TranslationService;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * TranslationService - Tương đương TranslationService bằng C#.
 * Dùng Azure Translator API để dịch văn bản tiếng Việt sang ngôn ngữ khác.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TranslationServiceImpl implements TranslationService {

    @Value("${app.azure-translator.key}")
    private String translatorKey;

    @Value("${app.azure-translator.endpoint}")
    private String endpoint;

    @Value("${app.azure-translator.region}")
    private String region;

    private final RestTemplate restTemplate;

    /**
     * Dịch một dòng văn bản
     */
    public String translateText(String text, String targetLanguage) {
        String url = endpoint + "/translate?api-version=3.0&to=" + targetLanguage;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Ocp-Apim-Subscription-Key", translatorKey);
        headers.set("Ocp-Apim-Subscription-Region", region);

        List<Map<String, String>> body = List.of(Map.of("Text", text));

        HttpEntity<List<Map<String, String>>> requestEntry = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<TranslationResponse[]> responseEntity = restTemplate.postForEntity(url, requestEntry, TranslationResponse[].class);
            TranslationResponse[] responseBody = responseEntity.getBody();

            if (responseBody != null && responseBody.length > 0 && responseBody[0].translations != null
                && !responseBody[0].translations.isEmpty()) {
                return responseBody[0].translations.get(0).text;
            }
        } catch (Exception e) {
            log.error("Azure Translator failed for text '{}'", text, e);
        }
        return text; // Return original on err
    }

    /**
     * Dịch đồng thời nhiều dòng văn bản
     */
    public Map<String, String> translateMultipleTexts(List<String> texts, String targetLanguage) {
        String url = endpoint + "/translate?api-version=3.0&to=" + targetLanguage;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Ocp-Apim-Subscription-Key", translatorKey);
        headers.set("Ocp-Apim-Subscription-Region", region);

        List<Map<String, String>> body = texts.stream()
                .map(t -> Map.of("Text", t))
                .collect(Collectors.toList());

        HttpEntity<List<Map<String, String>>> requestEntry = new HttpEntity<>(body, headers);
        Map<String, String> resultMap = new HashMap<>();

        try {
            ResponseEntity<TranslationResponse[]> responseEntity = restTemplate.postForEntity(url, requestEntry, TranslationResponse[].class);
            TranslationResponse[] responseBody = responseEntity.getBody();

            if (responseBody != null && responseBody.length == texts.size()) {
                for (int i = 0; i < texts.size(); i++) {
                    String translated = responseBody[i].translations.get(0).text;
                    resultMap.put(texts.get(i), translated);
                }
            } else {
                for (String t : texts) resultMap.put(t, t);
            }
        } catch (Exception e) {
            log.error("Azure Translator failed for multiple texts", e);
            for (String t : texts) resultMap.put(t, t);
        }
        return resultMap;
    }

    // Response models map Azure JSON response
    private static class TranslationResponse {
        @JsonProperty("translations")
        public List<Translation> translations;
    }

    private static class Translation {
        @JsonProperty("text")
        public String text;
        @JsonProperty("to")
        public String to;
    }
}
