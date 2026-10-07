package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Lịch sử tóm tắt tuần (F4.2). Job thứ Hai chỉ gửi notification — trang này cho chủ trung tâm
 * xem lại các tuần trước. Chỉ đọc bản READY; không gọi AI, không trừ credit.
 */
@RestController
@RequestMapping("/api/executive-summaries")
@RequiredArgsConstructor
@Tag(name = "Executive Summaries", description = "Read-only history of the Monday AI executive summary")
public class ExecutiveSummaryController {

    private final CallerContextService callerContextService;
    private final ObjectMapper objectMapper;

    @PersistenceContext
    private EntityManager entityManager;

    public record Bullet(String text, List<String> metricCodes) {}

    public record WeeklySummary(LocalDate weekStart, LocalDate weekEnd, List<Bullet> bullets) {}

    @GetMapping
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    @Transactional(readOnly = true)
    @Operation(summary = "[WEB] Recent weekly executive summaries for the root owner")
    public ResponseEntity<List<WeeklySummary>> list(@RequestParam(defaultValue = "8") int limit,
                                                    @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        // Bản tóm tắt dựng từ số liệu toàn chuỗi → chỉ chủ root, không mở cho chủ chi nhánh.
        if (!caller.isOwner() || !caller.isRootNode()) throw new ForbiddenException("Only the center owner can view weekly summaries.");
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT week_start, bullets_json FROM executive_weekly_summaries
                WHERE root_tenant_id = :rootId AND status = 'READY' AND bullets_json IS NOT NULL
                ORDER BY week_start DESC LIMIT :limit
                """).setParameter("rootId", caller.rootId()).setParameter("limit", Math.max(1, Math.min(limit, 26)))
                .getResultList();
        return ResponseEntity.ok(rows.stream().map(this::toSummary).toList());
    }

    private WeeklySummary toSummary(Object[] row) {
        LocalDate weekStart = row[0] instanceof java.sql.Date date ? date.toLocalDate() : LocalDate.parse(row[0].toString());
        try {
            JsonNode bullets = objectMapper.readTree(String.valueOf(row[1]));
            List<Bullet> items = new java.util.ArrayList<>();
            for (JsonNode bullet : bullets) {
                List<String> codes = new java.util.ArrayList<>();
                bullet.path("metric_codes").forEach(code -> codes.add(code.asText()));
                items.add(new Bullet(bullet.path("text").asText(), List.copyOf(codes)));
            }
            return new WeeklySummary(weekStart, weekStart.plusDays(6), List.copyOf(items));
        } catch (Exception error) {
            return new WeeklySummary(weekStart, weekStart.plusDays(6), List.of());
        }
    }
}
