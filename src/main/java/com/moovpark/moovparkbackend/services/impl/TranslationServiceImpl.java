package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.moovpark.moovparkbackend.services.TranslationService;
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

    /**
     * Dich 1 doan text sang nhieu lang trong 1 API call.
     *
     * WHY 1 API call cho N lang?
     *   → Azure Translator chap nhan multi `to` query param: ?to=en&to=zh&to=th...
     *     Response.translations la array tuong ung tung lang theo thu tu request.
     *     Tiet kiem N-1 round-trip latency (5 lang × ~300ms = 1.5s → 300ms).
     *
     * WHY skip text rong/null?
     *   → Tranh ton API quota cho payload rong; Azure se reject/return empty.
     *
     * WHY graceful degradation (return empty thay vi throw)?
     *   → Caller la @Async listener — exception khong giup gi nguoi dung. Log,
     *     tra empty → tenant van hien noi dung source. Sau co the retry job rieng.
     */
    /**
     * Map FE lang code → Azure-compatible code.
     *
     * WHY: Azure Translator dung BCP-47 language tags. Tieng Trung khong co code "zh"
     *      thuan — phai chon "zh-Hans" (Simplified, mainland CN) hoac "zh-Hant"
     *      (Traditional, HK/TW). Moovpark default Simplified vi target market chinh.
     *      Cac lang khac (vi/en/th/id/ms) Azure code trung khop FE → identity.
     */
    private static String toAzureLang(String code) {
        if (code == null) return null;
        return "zh".equalsIgnoreCase(code) ? "zh-Hans" : code;
    }

    /**
     * Normalize Azure response lang → FE internal code.
     * "zh-Hans" / "zh-Hant" → "zh" (Moovpark FE chi co 1 cot Chinese).
     */
    private static String fromAzureLang(String azureCode) {
        if (azureCode == null) return null;
        if (azureCode.startsWith("zh")) return "zh";
        return azureCode;
    }

    @Override
    public Map<String, String> translateToMany(String text, String fromLang, List<String> toLangs) {
        if (text == null || text.isBlank() || toLangs == null || toLangs.isEmpty()) {
            return Map.of();
        }

        // Build URL voi multi `to` params: /translate?api-version=3.0&from=vi&to=en&to=zh-Hans...
        StringBuilder urlBuilder = new StringBuilder(endpoint)
                .append("/translate?api-version=3.0");
        if (fromLang != null && !fromLang.isBlank()) {
            urlBuilder.append("&from=").append(toAzureLang(fromLang));
        }
        for (String to : toLangs) {
            urlBuilder.append("&to=").append(toAzureLang(to));
        }
        String url = urlBuilder.toString();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Ocp-Apim-Subscription-Key", translatorKey);
        headers.set("Ocp-Apim-Subscription-Region", region);

        HttpEntity<List<Map<String, String>>> request =
                new HttpEntity<>(List.of(Map.of("Text", text)), headers);

        Map<String, String> result = new HashMap<>();
        try {
            ResponseEntity<TranslationResponse[]> resp = restTemplate.postForEntity(
                    url, request, TranslationResponse[].class);
            TranslationResponse[] body = resp.getBody();
            if (body != null && body.length > 0 && body[0].translations != null) {
                // Azure tra ve translations theo dung thu tu toLangs gui di.
                // Normalize key ve FE internal code (vd "zh-Hans" → "zh") truoc khi store
                // → pick() lookup theo FE code se hit chinh xac.
                for (Translation t : body[0].translations) {
                    if (t.to != null && t.text != null) {
                        result.put(fromAzureLang(t.to), t.text);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Azure Translator translateToMany failed (from={}, to={})",
                    fromLang, toLangs, e);
        }
        return result;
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
