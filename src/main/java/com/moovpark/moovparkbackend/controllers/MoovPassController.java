package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * MoovPassController — MoovPass key lookup (web list + mobile card list).
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "MoovPass", description = "MoovPass key management — [APP] parent cards, [WEB] partner keys")
public class MoovPassController {

    private final MoovPassKeyRepository moovPassKeyRepository;

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    @Operation(summary = "[WEB] Get MoovPass keys for partner")
    @GetMapping("/api/moovpass/keys")
    public ResponseEntity<?> getKeys(@RequestParam Integer partnerId) {
        var keys = moovPassKeyRepository.findWithScanLogsByPartnerId(partnerId);

        var dto = keys.stream().map(k -> Map.<String, Object>of(
                "keyCode", k.getKeyCode(),
                "durationDays", k.getDurationDays(),
                "generatedAt", k.getGeneratedAt(),
                "firstScanAt", k.getFirstScanAt(),
                "status", k.isUsageExpired() ? "expired" : (k.getFirstScanAt() != null ? "used" : "unused")
        )).toList();

        return ResponseEntity.ok(Map.of("keys", dto));
    }

    @Operation(summary = "[WEB] Lookup a MoovPass key")
    @GetMapping("/api/moovpass/keys/lookup")
    public ResponseEntity<?> lookupKey(@RequestParam String keyCode) {
        return moovPassKeyRepository.findByKeyCode(keyCode)
                .map(k -> ResponseEntity.ok((Object) k))
                .orElse(ResponseEntity.status(404).body(Map.of("error", "Key not found.")));
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] Mobile endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP - Parent] Lấy danh sách thẻ MoovPass thuộc về 1 parent.
     * Thay thế endpoint .NET cũ {@code /api/Kidsmoov/get-card-list}.
     */
    @Operation(summary = "[APP] Get MoovPass cards owned by a parent")
    @GetMapping("/api/app/moovpass/cards")
    public ResponseEntity<?> getCardsByParent(@RequestParam Integer parentId) {
        var cards = moovPassKeyRepository.findByParentIdOrderByGeneratedAtDesc(parentId);

        // WHY map thủ công: giữ response gọn, tránh leak internal fields của entity.
        var dto = cards.stream().map(k -> {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", k.getId());
            m.put("keyCode", k.getKeyCode());
            m.put("passCategory", k.getPassCategory() != null ? k.getPassCategory().name() : null);
            m.put("durationDays", k.getDurationDays());
            m.put("generatedAt", k.getGeneratedAt());
            m.put("firstScanAt", k.getFirstScanAt());
            m.put("studentName", k.getStudent() != null ? k.getStudent().getFullName() : null);
            m.put("className", k.getClassEntity() != null ? k.getClassEntity().getClassName() : null);
            m.put("status", k.isUsageExpired() ? "expired"
                    : (k.getFirstScanAt() != null ? "used" : "unused"));
            return m;
        }).toList();

        return ResponseEntity.ok(dto);
    }
}
