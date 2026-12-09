package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.crm.CrmFormEventService;
import com.moovpark.moovparkbackend.services.crm.CrmFormEventService.TicketView;
import com.moovpark.moovparkbackend.services.crm.CrmFormSubmissionService;
import com.moovpark.moovparkbackend.services.crm.CrmFormSubmissionService.PublicForm;
import com.moovpark.moovparkbackend.services.crm.CrmFormSubmissionService.Result;
import com.moovpark.moovparkbackend.services.crm.CrmFormSubmissionService.Submit;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Form công khai do marketing tạo trong CRM (Phase F): đọc định nghĩa và gửi câu trả lời. Không cần đăng nhập.
 *
 * <p>Thứ tự chốt chặn giống form liên hệ: honeypot, hạn mức theo (IP, form), Turnstile, rồi trần tổng của form. Trần tổng
 * chỉ tính sau Turnstile để vài IP gửi rác không khoá form của người thật.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/public/crm/forms")
@RequiredArgsConstructor
@Tag(name = "CRM forms", description = "Form công khai của CRM")
public class CrmFormPublicController {

    static final String BOT_ACTION = "crm_form";
    private static final String DEDUP_ENDPOINT = "crm_form";
    private static final Duration DUPLICATE_COOLDOWN = Duration.ofMinutes(10);
    /** Cạnh tối đa của QR vé công khai. Token không cần hạn mức, nhưng việc vẽ ảnh thì tốn CPU: không cho vẽ 2048 px lặp lại. */
    private static final int PUBLIC_QR_MAX = 640;
    private static final Pattern IDEMPOTENCY = Pattern.compile("^[A-Za-z0-9-]{8,64}$");

    private final CrmFormSubmissionService service;
    private final CrmFormEventService eventService;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;
    private final PublicIntakeDeduplicationService deduplication;

    /** @param website ô bẫy: người thật không thấy nên không điền. */
    public record SubmitRequest(Map<String, Object> answers, String idempotencyKey, Map<String, String> utm, String referrer,
                                String botToken, String website) {
    }

    @Operation(summary = "[WEB] Định nghĩa form công khai (chỉ form đã xuất bản hoặc đã đóng)")
    @GetMapping("/{slug}")
    public PublicForm get(@PathVariable String slug) {
        return service.publicForm(slug);
    }

    @Operation(summary = "[WEB] Gửi câu trả lời form công khai")
    @PostMapping("/{slug}/submissions")
    public ResponseEntity<?> submit(@PathVariable String slug, @RequestBody SubmitRequest request, HttpServletRequest http) {
        if (request.website() != null && !request.website().isBlank()) {
            log.info("CRM form honeypot tripped");
            return success(new Result(null, null));
        }
        // Slug bịa trả 404 ngay: không cho xoay slug ngẫu nhiên để lấy hạn mức mới, đốt lượt Turnstile và tạo khoá hạn mức vô hạn.
        service.requirePublic(slug);
        String ip = ipResolver.resolve(http);
        // Ngoài try/catch: 429 phải tới GlobalExceptionHandler.
        if (!rateLimiter.tryAcquireCrmFormIp(ip, slug)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        botVerification.verify(request.botToken(), BOT_ACTION, RequestOrigin.hostname(http), ip);
        if (!rateLimiter.tryAcquireCrmFormTotal(slug)) {
            throw new RateLimitedException("This form is receiving too many submissions. Please try again later.");
        }
        String key = request.idempotencyKey();
        if (key == null || !IDEMPOTENCY.matcher(key).matches()) {
            throw new BusinessException("CRM_FORM_IDEMPOTENCY_INVALID", "Thiếu mã chống gửi trùng");
        }

        // Bấm gửi hai lần liên tiếp cùng nội dung chỉ tính một lượt (mã chống trùng chỉ chặn đúng cùng một lần tải trang).
        Map<String, Object> answers = request.answers() == null ? Map.of() : request.answers();
        var claim = deduplication.claim(DEDUP_ENDPOINT, DUPLICATE_COOLDOWN, slug, String.valueOf(new TreeMap<>(answers)));
        if (!claim.accepted()) return success(service.publicResult(slug));
        try {
            Result result = service.submit(slug, new Submit(answers, key, request.utm(), request.referrer()));
            return success(result);
        } catch (RuntimeException ex) {
            // Lỗi dữ liệu hay form đóng: cho gửi lại ngay thay vì bắt chờ hết thời gian chống trùng.
            deduplication.release(claim);
            throw ex;
        }
    }

    // ───────────────────────── vé sự kiện (Phase F2) ─────────────────────────
    // Bí mật là token 256 bit trong đường dẫn, nên không cần hạn mức: đoán trúng một token là bất khả thi.

    @Operation(summary = "[WEB] Trang vé của chủ vé (token trong link thư xác nhận)")
    @GetMapping("/tickets/{token}")
    public ResponseEntity<TicketView> ticket(@PathVariable String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(eventService.ticket(token));
    }

    @Operation(summary = "[WEB] Chủ vé tự huỷ đăng ký (người chờ lâu nhất được đôn lên)")
    @PostMapping("/tickets/{token}/cancel")
    public ResponseEntity<TicketView> cancel(@PathVariable String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(eventService.cancelByToken(token));
    }

    @Operation(summary = "[WEB] Tải file lịch .ics của vé")
    @GetMapping("/tickets/{token}/event.ics")
    public ResponseEntity<byte[]> ics(@PathVariable String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType("text/calendar; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("event.ics").build().toString())
                .body(eventService.ics(token));
    }

    @Operation(summary = "[WEB] Mã QR của vé (chỉ mang mã ngắn để check-in)")
    @GetMapping("/tickets/{token}/qr.png")
    public ResponseEntity<byte[]> qr(@PathVariable String token, @RequestParam(defaultValue = "512") int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_PNG)
                .body(eventService.qr(token, Math.min(Math.max(size, 128), PUBLIC_QR_MAX)));
    }

    private static ResponseEntity<?> success(Result result) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("successMessage", result.successMessage());
        body.put("redirectUrl", result.redirectUrl());
        // Chỉ form sự kiện mới có vé: token để trang vé của chính người vừa đăng ký, trạng thái REGISTERED / WAITLISTED / ALREADY_REGISTERED.
        body.put("ticketToken", result.ticketToken());
        body.put("ticketStatus", result.ticketStatus());
        return ResponseEntity.ok(body);
    }
}
