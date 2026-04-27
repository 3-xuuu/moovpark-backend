package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.Faq;
import com.moovpark.moovparkbackend.services.FaqService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "FAQ", description = "Quản lý câu hỏi thường gặp")
public class FaqController {

    private final FaqService faqService;

    // --- PUBLIC ENDPOINTS ---

    @Operation(summary = "[PUBLIC] Lấy danh sách FAQ của Partner (localized)")
    @GetMapping("/public/faqs/{partnerId}")
    public ResponseEntity<?> getPublicFaqs(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(faqService.getPublicFaqs(partnerId, resolved));
    }

    // --- ADMIN ENDPOINTS ---

    @Operation(summary = "[ADMIN] Lấy tất cả FAQ của Partner")
    @GetMapping("/faqs/by-partner/{partnerId}")
    public ResponseEntity<?> getAdminFaqs(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(faqService.getAdminFaqs(partnerId));
    }

    @Operation(summary = "[ADMIN] Tạo FAQ mới")
    @PostMapping("/faqs")
    public ResponseEntity<?> createFaq(@RequestBody Faq faq) {
        return ResponseEntity.ok(faqService.createFaq(faq));
    }

    @Operation(summary = "[ADMIN] Cập nhật FAQ")
    @PutMapping("/faqs/{id}")
    public ResponseEntity<?> updateFaq(@PathVariable Integer id, @RequestBody Faq faq) {
        return ResponseEntity.ok(faqService.updateFaq(id, faq));
    }

    @Operation(summary = "[ADMIN] Xóa FAQ")
    @DeleteMapping("/faqs/{id}")
    public ResponseEntity<?> deleteFaq(@PathVariable Integer id) {
        faqService.deleteFaq(id);
        return ResponseEntity.ok().build();
    }
}
