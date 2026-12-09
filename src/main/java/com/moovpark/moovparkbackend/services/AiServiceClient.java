package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.exceptions.AiServiceException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * AiServiceClient — BE gọi moovpark-ai-service (plan AI_SERVICE §8 B6/B8/B9, §7).
 *
 * WHY BE làm proxy cho admin (thay vì FE gọi thẳng ai-service)?
 *   → BE đã có JWT + role + CallerContext; ai-service KHÔNG có JWT (plan §12). BE ép
 *     partnerId = root rồi gọi ai-service bằng service-key → không chia sẻ JWT secret,
 *     không IDOR (client không tự chọn partnerId).
 *
 * Lỗi mạng → AiServiceException 503, lỗi provider → 502, hết credit → 402, kèm message ngắn (FE hiện toast), không nuốt im.
 */
@Slf4j
@Service
public class AiServiceClient {

    private final RestClient rest;
    /** Admin reads must fail fast when the AI box hangs; LLM calls keep the long timeout. */
    private final RestClient adminRest;
    private final String serviceKey;

    public AiServiceClient(@Value("${app.ai.base-url}") String baseUrl,
                           @Value("${app.ai.service-key:}") String serviceKey) {
        // Timeout tường minh: mặc định RestClient KHÔNG timeout → 1 lần LLM treo là giữ thread mãi.
        // Growth profile có deadline 60s; chừa thêm 10s để transport dọn dẹp và trả lỗi rõ ràng.
        this.rest = RestClient.builder().baseUrl(baseUrl).requestFactory(factory(Duration.ofSeconds(70))).build();
        this.adminRest = RestClient.builder().baseUrl(baseUrl).requestFactory(factory(Duration.ofSeconds(15))).build();
        this.serviceKey = serviceKey == null ? "" : serviceKey;
    }

    /**
     * TC-G-08: the JDK HttpClient factory, not SimpleClientHttpRequestFactory — HttpURLConnection cannot send PATCH
     * (chat rename failed with "AI service unavailable"). HTTP/1.1 is forced: the AI service is plain-HTTP uvicorn and
     * must not see an h2c upgrade attempt.
     */
    private static JdkClientHttpRequestFactory factory(Duration readTimeout) {
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(readTimeout);
        return factory;
    }

    private RestClient.RequestHeadersSpec<?> auth(RestClient.RequestHeadersSpec<?> spec) {
        return serviceKey.isBlank() ? spec : spec.header("X-AI-Service-Key", serviceKey);
    }

    private JsonNode call(RestClient.RequestHeadersSpec<?> spec, String what) {
        return call(rest, spec, what);
    }

    private JsonNode call(RestClient client, RestClient.RequestHeadersSpec<?> spec, String what) {
        try {
            return auth(spec)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        int code = res.getStatusCode().value();
                        if (code == 402) throw AiServiceException.creditsExhausted();
                        // 5xx / 429 = provider or ai-service failure → 502; other 4xx stay a plain 400 (bad request, 404 on delete).
                        if (code >= 500 || code == 429) {
                            log.warn("AI service {} failed: {}", what, res.getStatusCode());
                            throw AiServiceException.providerFailed("AI service " + what + " failed: " + res.getStatusCode());
                        }
                        throw new BusinessException("AI service " + what + " failed: " + res.getStatusCode());
                    })
                    .body(JsonNode.class);
        } catch (ResourceAccessException e) {
            log.warn("AI service {} unreachable: {}", what, e.getMessage());
            throw AiServiceException.unavailable();
        } catch (RestClientException e) {
            // Unreadable / non-JSON body from ai-service: it answered, but with unusable output.
            log.warn("AI service {} returned unusable response: {}", what, e.getMessage());
            throw AiServiceException.providerFailed("AI service " + what + " returned an invalid response.");
        }
    }

    // ── KB ──────────────────────────────────────────────────────────────

    public JsonNode listKbDocuments(Integer partnerId) {
        return call(rest.get().uri("/api/kb/documents?partnerId={p}", partnerId), "kb list");
    }

    public JsonNode uploadKbDocument(Integer partnerId, String title, String createdBy, MultipartFile file) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("partnerId", String.valueOf(partnerId));
        if (title != null && !title.isBlank()) form.add("title", title);
        if (createdBy != null) form.add("createdBy", createdBy);
        try {
            ByteArrayResource res = new ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return file.getOriginalFilename();
                }
            };
            form.add("file", res);
        } catch (IOException e) {
            throw new BusinessException("Cannot read uploaded file.");
        }
        return call(rest.post().uri("/api/kb/documents").contentType(MediaType.MULTIPART_FORM_DATA).body(form), "kb upload");
    }

    public void deleteKbDocument(Integer partnerId, String docId) {
        try {
            call(rest.delete().uri("/api/kb/documents/{id}?partnerId={p}", docId, partnerId), "kb delete");
        } catch (BusinessException e) {
            // TC-J-284/J-085: DELETE is idempotent. A document already removed (or a
            // global doc the caller cannot see) should be a no-op, not a 400.
            if (String.valueOf(e.getMessage()).contains("404")) return;
            throw e;
        }
    }

    // ── Settings ────────────────────────────────────────────────────────

    public JsonNode getSettings(Integer partnerId) {
        return call(adminRest, adminRest.get().uri("/api/settings/{p}", partnerId), "settings get");
    }

    public JsonNode putSettings(Integer partnerId, Map<String, Object> body) {
        return call(adminRest, adminRest.put().uri("/api/settings/{p}", partnerId).contentType(MediaType.APPLICATION_JSON).body(body), "settings put");
    }

    // ── Migration Center (MIGRATION_CENTER_PLAN B10) ────────────────────
    /** Gợi ý map cột nguồn → trường MoovOS. Timeout 45s chung; lỗi → caller giữ heuristic. */
    public JsonNode mapColumns(Map<String, Object> body) {
        return call(rest.post().uri("/api/migration/map-columns").contentType(MediaType.APPLICATION_JSON).body(body), "map columns");
    }

    // ── Dịch nội dung tenant (thay Azure Translator) ─────────────────────
    /**
     * Dịch một lượt ô chữ (chữ thường hoặc HTML) sang một ngôn ngữ. Client {@code rest} (70s) vì ai-service tự chặn ở 60s.
     * Ai-service không trừ credit của tenant. Lỗi theo {@link #call}: 502/503/400 → ném, caller (job dịch) coi cả lượt là hỏng.
     */
    public JsonNode translateContent(Map<String, Object> body) {
        return call(rest.post().uri("/api/content/translate").contentType(MediaType.APPLICATION_JSON).body(body), "content translate");
    }

    // ── Evaluation (plan §7) ─────────────────────────────────────────────

    /** Nháp nhận xét báo cáo. Timeout dài hơn (LLM thinking) — 30s theo plan B4. */
    public JsonNode reportDraft(Map<String, Object> body) {
        return call(rest.post().uri("/api/evaluation/report-draft").contentType(MediaType.APPLICATION_JSON).body(body), "report draft");
    }

    /** One-time classification for legacy template sections; result is still pending admin review. */
    public JsonNode suggestSkillMappings(Map<String, Object> body) {
        return call(rest.post().uri("/api/evaluation/skill-mapping")
                .contentType(MediaType.APPLICATION_JSON).body(body), "skill mapping");
    }

    /** Longitudinal growth profile; ai-service owns 8-credit reserve/settle. */
    public JsonNode growthProfile(Map<String, Object> body) {
        return call(rest.post().uri("/api/evaluation/growth-profile")
                .contentType(MediaType.APPLICATION_JSON).body(body), "growth profile");
    }

    /** Evidence-bound churn explanation; ai-service owns one-credit reserve/settle. */
    public JsonNode churnExplanation(Map<String, Object> body) {
        return call(rest.post().uri("/api/evaluation/churn-explanation")
                .contentType(MediaType.APPLICATION_JSON).body(body), "churn explanation");
    }

    /** Batch satisfaction classifier; ai-service owns one-credit reserve/settle. */
    public JsonNode satisfactionClassification(Map<String, Object> body) {
        return call(rest.post().uri("/api/evaluation/satisfaction-classification")
                .contentType(MediaType.APPLICATION_JSON).body(body), "satisfaction classification");
    }

    public JsonNode satisfactionSummary(Map<String, Object> body) {
        return call(rest.post().uri("/api/evaluation/satisfaction-summary")
                .contentType(MediaType.APPLICATION_JSON).body(body), "satisfaction summary");
    }

    /** Private teacher coaching; ai-service owns four-credit reserve/settle. */
    public JsonNode teacherCoaching(Map<String, Object> body) {
        return call(rest.post().uri("/api/evaluation/teacher-coaching")
                .contentType(MediaType.APPLICATION_JSON).body(body), "teacher coaching");
    }

    public JsonNode voiceNotes(Map<String, Object> body) {
        return call(rest.post().uri("/api/evaluation/voice-notes")
                .contentType(MediaType.APPLICATION_JSON).body(body), "voice notes");
    }

    public JsonNode executiveWeeklySummary(Map<String, Object> body) {
        return call(rest.post().uri("/api/evaluation/executive-weekly-summary")
                .contentType(MediaType.APPLICATION_JSON).body(body), "executive weekly summary");
    }

    public JsonNode salesMessageDraft(Map<String, Object> body) {
        return call(rest.post().uri("/api/evaluation/sales-message-draft")
                .contentType(MediaType.APPLICATION_JSON).body(body), "sales message draft");
    }

    /** Tenant-scoped chat thumbs/comments stored by ai-service. */
    public JsonNode satisfactionFeedback(Integer rootId, java.util.List<Integer> partnerIds,
                                         java.time.LocalDateTime from, int limit, Long afterId) {
        String ids = partnerIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        return call(rest.get().uri(builder -> {
            builder.path("/api/evaluation/satisfaction-feedback")
                    .queryParam("root_id", rootId)
                    .queryParam("partner_ids", ids)
                    .queryParam("from", from.toString())
                    .queryParam("limit", limit);
            if (afterId != null) builder.queryParam("after_id", afterId);
            return builder.build();
        }), "satisfaction feedback");
    }

    // ── Usage (plan §16.7) ───────────────────────────────────────────────

    public JsonNode usageForRoot(Integer rootId, String from, String to) {
        return call(adminRest, adminRest.get().uri("/api/usage/{r}?from={f}&to={t}", rootId, from == null ? "" : from, to == null ? "" : to), "usage");
    }

    public JsonNode usageAllRoots(String from, String to) {
        return call(adminRest, adminRest.get().uri("/api/usage?from={f}&to={t}", from == null ? "" : from, to == null ? "" : to), "usage all");
    }

    /**
     * Phần TIÊU THỤ của ví credit tháng này (AI_ADDON_PRICING_PLAN §3.2).
     *
     * Chỉ trả đã-tiêu/đang-giữ; hạn mức được cấp là của BE, ai-service không biết.
     * Ghép hai nửa ở {@code AiCreditBalanceService}.
     */
    public JsonNode credits(Integer rootId, String monthStart) {
        return call(adminRest, adminRest.get().uri("/api/credits/{r}?monthStart={m}", rootId, monthStart), "credits");
    }

    /** Ledger tenant-safe: ai-service đã loại cost/shape nội bộ khỏi response. */
    public JsonNode creditLedger(Integer rootId, String from, String to, String cursor, Integer limit) {
        return call(adminRest, adminRest.get().uri(builder -> builder
                .path("/api/credits/{r}/ledger")
                .queryParamIfPresent("from", java.util.Optional.ofNullable(from))
                .queryParamIfPresent("to", java.util.Optional.ofNullable(to))
                .queryParamIfPresent("cursor", java.util.Optional.ofNullable(cursor))
                .queryParam("limit", limit == null ? 30 : limit)
                .build(rootId)), "credit ledger");
    }

    // ── Sandbox (tab Chat thử) ──────────────────────────────────────────

    /** Token ký HMAC cho mode sandbox của owner — thiếu thì ai-service từ chối (audit 2026-09-15 P0-3). */
    public JsonNode sandboxToken(Integer partnerId) {
        return call(rest.post().uri("/api/sandbox/token").contentType(MediaType.APPLICATION_JSON).body(Map.of("partnerId", partnerId)), "sandbox token");
    }

    // ── Chats ───────────────────────────────────────────────────────────

    public JsonNode listChats(Integer partnerId, boolean sandbox) {
        return call(rest.get().uri("/api/conversation/partner/{p}/chats?sandbox={s}", partnerId, sandbox), "chat list");
    }

    public JsonNode listChats(Integer partnerId, boolean sandbox, Integer page, Integer limit) {
        if (page == null && limit == null) return listChats(partnerId, sandbox);
        return call(rest.get().uri("/api/conversation/partner/{p}/chats?sandbox={s}&page={page}&limit={limit}",
                partnerId, sandbox, page == null ? 0 : page, limit == null ? 20 : limit), "chat page");
    }

    public JsonNode renameChat(Integer partnerId, String chatId, String title) {
        return call(rest.patch().uri("/api/conversation/partner/{p}/chats/{c}", partnerId, chatId)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("title", title)), "chat rename");
    }

    public void deleteChat(Integer partnerId, String chatId) {
        call(rest.delete().uri("/api/conversation/partner/{p}/chats/{c}", partnerId, chatId), "chat delete");
    }

    public JsonNode chatMessages(Integer partnerId, String chatId) {
        return call(rest.get().uri("/api/conversation/partner/{p}/chats/{c}/messages", partnerId, chatId), "chat messages");
    }

    /** B7 — quyền xoá dữ liệu: xoá chat của customer. Fire-and-forget. */
    public void deleteCustomerChatsAsync(Integer partnerId, Integer customerId) {
        CompletableFuture.runAsync(() -> {
            try {
                auth(rest.delete().uri("/api/conversation/partner/{p}/user/{c}", partnerId, customerId))
                        .retrieve().toBodilessEntity();
            } catch (Exception e) {
                log.warn("AI chat delete failed for partner {} customer {}: {}", partnerId, customerId, e.getMessage());
            }
        });
    }

    /** B9 — center sửa FAQ/pricing/suggested/profile → ai-service bỏ cache tenant. Fire-and-forget. */
    public void invalidateCacheAsync(Integer partnerId) {
        if (partnerId == null) return;
        CompletableFuture.runAsync(() -> {
            try {
                auth(rest.post().uri("/api/cache/invalidate/{p}", partnerId)).retrieve().toBodilessEntity();
            } catch (Exception e) {
                log.debug("AI cache invalidate skipped for {}: {}", partnerId, e.getMessage());
            }
        });
    }
}
