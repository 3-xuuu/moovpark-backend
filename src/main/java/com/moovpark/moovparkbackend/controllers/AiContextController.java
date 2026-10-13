package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AiContextResponse;
import com.moovpark.moovparkbackend.dto.response.AiContextSlice;
import com.moovpark.moovparkbackend.security.AiServiceKeyGuard;
import com.moovpark.moovparkbackend.services.AiContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * AiContextController — cung cấp gói kiến thức public theo partnerId cho Moov AI.
 *
 * WHY path dưới /api/public nhưng vẫn gate service-key?
 *   → Path /api/public/** đã permitAll ở Security (server-to-server, không JWT).
 *     Dữ liệu trả về CHỈ là public (như landing) nên không nhạy cảm hơn. Service-
 *     key là lớp chống scrape + để về sau siết/nới không đụng Security config.
 *
 * WHY không còn "key rỗng = bỏ qua gate"?
 *   → Đợt E MỤC 0-A: fail-open khi thiếu cấu hình là chính lỗ hổng bị audit phát
 *     hiện ở AiCreditWalletController (cùng pattern copy-paste). {@link AiServiceKeyGuard}
 *     giờ luôn đòi khớp khoá ở tầng request; "cho phép chạy khi chưa có khoá" chỉ còn
 *     ở tầng KHỞI ĐỘNG ứng dụng (profile dev/test), xem javadoc của guard.
 *
 * WHY tách slice endpoint (programs/teachers/…) thay vì chỉ 1 gói gộp?
 *   → Moov AI thường chỉ cần 1 nhóm dữ liệu cho 1 câu hỏi → gọi đúng slice để
 *     giảm token nạp vào LLM. Endpoint gộp {@code /{partnerId}} giữ lại cho
 *     backward-compat (deprecated).
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/ai-context")
@Tag(name = "AI Context", description = "Public knowledge bundle per tenant for Moov AI")
public class AiContextController {

    private final AiContextService aiContextService;
    private final AiServiceKeyGuard serviceKeyGuard;

    @Operation(summary = "[Deprecated] Get FULL public AI knowledge bundle. "
            + "Ưu tiên các slice endpoint (/programs, /teachers, …) để giảm token.")
    @Deprecated
    @GetMapping("/{partnerId}")
    public ResponseEntity<AiContextResponse> getContext(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getContext(partnerId, lang));
    }

    @Operation(summary = "Thông tin liên hệ + giới thiệu trung tâm.")
    @GetMapping("/{partnerId}/profile")
    public ResponseEntity<AiContextSlice<AiContextResponse.Profile>> getProfile(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getProfile(partnerId, lang));
    }

    @Operation(summary = "Chương trình học (kèm course + lesson).")
    @GetMapping("/{partnerId}/programs")
    public ResponseEntity<AiContextSlice<List<AiContextResponse.Program>>> getPrograms(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getPrograms(partnerId, lang));
    }

    @Operation(summary = "Đội ngũ giáo viên.")
    @GetMapping("/{partnerId}/teachers")
    public ResponseEntity<AiContextSlice<List<AiContextResponse.Teacher>>> getTeachers(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getTeachers(partnerId, lang));
    }

    @Operation(summary = "Câu hỏi thường gặp (FAQ).")
    @GetMapping("/{partnerId}/faqs")
    public ResponseEntity<AiContextSlice<List<AiContextResponse.Faq>>> getFaqs(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getFaqs(partnerId, lang));
    }

    @Operation(summary = "Gói MoovPass (Entry/Day/Session pass) đang áp dụng — không phải học phí lớp.")
    @GetMapping("/{partnerId}/pricing")
    public ResponseEntity<AiContextSlice<List<AiContextResponse.Pricing>>> getPricing(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getPricing(partnerId, lang));
    }

    @Operation(summary = "Gói học phí đang áp dụng (tuition_plans). Giá theo lớp xem /classes[].tuition.")
    @GetMapping("/{partnerId}/tuition-plans")
    public ResponseEntity<AiContextSlice<List<AiContextResponse.TuitionPlanItem>>> getTuitionPlans(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getTuitionPlans(partnerId, lang));
    }

    @Operation(summary = "Đánh giá phụ huynh (tên đã mask PII).")
    @GetMapping("/{partnerId}/reviews")
    public ResponseEntity<AiContextSlice<AiContextResponse.Reviews>> getReviews(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getReviews(partnerId, lang));
    }

    @Operation(summary = "Sự kiện public đang hiển thị (workshop/camp…).")
    @GetMapping("/{partnerId}/events")
    public ResponseEntity<AiContextSlice<List<AiContextResponse.Event>>> getEvents(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getEvents(partnerId, lang));
    }

    @Operation(summary = "Lớp đang mở nhận học sinh.")
    @GetMapping("/{partnerId}/classes")
    public ResponseEntity<AiContextSlice<List<AiContextResponse.ClassInfo>>> getClasses(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getClasses(partnerId, lang));
    }

    @Operation(summary = "Buổi còn nhận học thử trong 30 ngày tới (lớp bật học thử, còn chỗ, không PII).")
    @GetMapping("/{partnerId}/trial-slots")
    public ResponseEntity<AiContextSlice<List<AiContextResponse.TrialSlotItem>>> getTrialSlots(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getTrialSlots(partnerId, lang));
    }

    @Operation(summary = "Lịch học public (không PII). from/to = yyyy-MM-dd; "
            + "bỏ trống → hôm nay .. +30 ngày.")
    @GetMapping("/{partnerId}/schedule")
    public ResponseEntity<AiContextSlice<List<AiContextResponse.ScheduleItem>>> getSchedule(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getSchedule(partnerId, lang, from, to));
    }

    @Operation(summary = "Câu hỏi gợi ý center tự thiết lập (localized) — AI show cho visitor.")
    @GetMapping("/{partnerId}/suggested-questions")
    public ResponseEntity<AiContextSlice<List<String>>> getSuggestedQuestions(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(aiContextService.getSuggestedQuestions(partnerId, lang));
    }
}
