package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.AiSuggestedQuestion;
import com.moovpark.moovparkbackend.services.AiSuggestedQuestionService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * AiSuggestedQuestionController — CRUD câu hỏi gợi ý (admin) + endpoint public (localized).
 *
 * <p>Mirror {@link FaqController}: nhánh /public/** đã permitAll ở Security, nhánh
 * admin nằm dưới /api/** (yêu cầu JWT). Tối đa 5 câu / partner (enforce ở service).</p>
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "AI Suggested Questions", description = "Câu hỏi gợi ý cho Moov AI theo tenant")
public class AiSuggestedQuestionController {

    private final AiSuggestedQuestionService service;

    // --- PUBLIC ---

    @Operation(summary = "[PUBLIC] Câu hỏi gợi ý đang bật của partner (localized)")
    @GetMapping("/public/ai-suggested-questions/{partnerId}")
    public ResponseEntity<?> getPublic(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(service.getPublic(partnerId, resolved));
    }

    // --- ADMIN ---

    @Operation(summary = "[ADMIN] Tất cả câu hỏi gợi ý của partner")
    @GetMapping("/ai-suggested-questions/by-partner/{partnerId}")
    public ResponseEntity<?> getAdmin(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(service.getAdmin(partnerId));
    }

    @Operation(summary = "[ADMIN] Tạo câu hỏi gợi ý (tối đa 5)")
    @PostMapping("/ai-suggested-questions")
    public ResponseEntity<?> create(@RequestBody AiSuggestedQuestion question) {
        return ResponseEntity.ok(service.create(question));
    }

    @Operation(summary = "[ADMIN] Cập nhật câu hỏi gợi ý")
    @PutMapping("/ai-suggested-questions/{id}")
    public ResponseEntity<?> update(@PathVariable Integer id, @RequestBody AiSuggestedQuestion question) {
        return ResponseEntity.ok(service.update(id, question));
    }

    @Operation(summary = "[ADMIN] Xóa câu hỏi gợi ý")
    @DeleteMapping("/ai-suggested-questions/{id}")
    public ResponseEntity<?> delete(@PathVariable Integer id) {
        service.delete(id);
        return ResponseEntity.ok().build();
    }
}
