package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.TranslationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/translate")
@RequiredArgsConstructor
@Tag(name = "Translation", description = "Azure Text Translation APIs")
public class TranslationController {

    private final TranslationService translationService;

    @Operation(summary = "Translate single text to target language (e.g., 'en', 'vi')")
    @GetMapping
    public ResponseEntity<?> translate(@RequestParam String text, @RequestParam String lang) {
        String translatedText = translationService.translateText(text, lang);
        return ResponseEntity.ok(Map.of("translatedText", translatedText));
    }

    @Operation(summary = "Translate multiple texts to target language")
    @PostMapping("/multiple")
    public ResponseEntity<?> translateMultiple(@RequestBody TranslateMultipleRequest request) {
        if (request.texts == null || request.texts.isEmpty() || request.lang == null || request.lang.isEmpty()) {
            return ResponseEntity.badRequest().body("Danh sách văn bản hoặc ngôn ngữ không hợp lệ.");
        }

        Map<String, String> translations = translationService.translateMultipleTexts(request.texts, request.lang);
        return ResponseEntity.ok(translations);
    }

    public record TranslateMultipleRequest(List<String> texts, String lang) {}
}
