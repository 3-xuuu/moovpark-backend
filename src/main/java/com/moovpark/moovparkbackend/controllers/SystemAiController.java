package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * SystemAiController — Global KB (plan AI_SERVICE §8 B8). partner_id = 0: chính sách chuỗi
 * MoovPark soạn, mọi tenant đều search thấy. Route /api/system/ai/** gate SYSTEM_ADMIN ở Security.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/system/ai")
@Tag(name = "AI System", description = "Global knowledge base for Moov AI (SYSTEM_ADMIN)")
public class SystemAiController {

    /** partner_id của KB toàn hệ thống trong ai-service. */
    private static final int GLOBAL = 0;

    private final AiServiceClient ai;

    @Operation(summary = "[SYSTEM_ADMIN] Tài liệu KB toàn hệ thống")
    @GetMapping("/kb/documents")
    public ResponseEntity<JsonNode> list() {
        return ResponseEntity.ok(ai.listKbDocuments(GLOBAL));
    }

    @Operation(summary = "[SYSTEM_ADMIN] Upload tài liệu KB toàn hệ thống")
    @PostMapping(value = "/kb/documents", consumes = "multipart/form-data")
    public ResponseEntity<JsonNode> upload(@AuthenticationPrincipal User user,
                                           @RequestPart("file") MultipartFile file,
                                           @RequestPart(value = "title", required = false) String title) {
        return ResponseEntity.accepted().body(ai.uploadKbDocument(GLOBAL, title, user.getUsername(), file));
    }

    @Operation(summary = "[SYSTEM_ADMIN] Usage Moov AI theo từng trường (cost/lượt/lead)")
    @GetMapping("/usage")
    public ResponseEntity<JsonNode> usage(@RequestParam(required = false) String from,
                                          @RequestParam(required = false) String to) {
        return ResponseEntity.ok(ai.usageAllRoots(from, to));
    }

    @Operation(summary = "[SYSTEM_ADMIN] Xoá tài liệu KB toàn hệ thống")
    @DeleteMapping("/kb/documents/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        ai.deleteKbDocument(GLOBAL, id);
        return ResponseEntity.noContent().build();
    }
}
