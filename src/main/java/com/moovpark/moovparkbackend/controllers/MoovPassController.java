package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassScanLogRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.services.MoovPassService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * MoovPassController — quản lý thẻ MoovPass cho partner/center.
 *
 * Mapping từ C# MoovPassController:
 *   GET  /ManagerMoovPassKey    → GET  /api/moovpass/keys
 *   POST /checkin               → (đã migrate sang /api/auth/checkin trong AuthController)
 *   GET  /Employees             → (đã migrate sang /api/partners/{id}/staff)
 *   POST /SaveStaff             → (đã migrate sang /api/partners/{id}/staff)
 *   POST /ToggleStaffStatus     → (đã migrate sang /api/partners/.../toggle)
 *
 * Controller này chỉ xử lý MoovPass-specific: quản lý key inventory.
 */
@RestController
@RequestMapping("/api/moovpass")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "MoovPass", description = "MoovPass key management")
public class MoovPassController {

    private final MoovPassKeyRepository moovPassKeyRepository;
    private final MoovPassScanLogRepository scanLogRepository;
    private final StaffRepository staffRepository;

    /**
     * GET /api/moovpass/keys?partnerId=
     * Tương đương MoovPassController.ManagerMoovPassKey()
     *
     * Lấy danh sách MoovPassKey với scan logs kèm theo → DTO projection.
     */
    @Operation(summary = "Get MoovPass keys with scan history for partner")
    @GetMapping("/keys")
    public ResponseEntity<?> getKeys(@RequestParam Integer partnerId) {
        var keys = moovPassKeyRepository.findWithScanLogsByPartnerId(partnerId);

        var dto = keys.stream().map(k -> {
            var scanLogs = k.getScanLogs() != null ? k.getScanLogs() : List.of();

//            long daysUsed = scanLogs.stream()
//                    .map(sl -> sl.getScannedDate())
//                    .distinct()
//                    .count();
//
//            String lastStaff = scanLogs.stream()
//                    .filter(sl -> sl.getStaff() != null)
//                    .max(java.util.Comparator.comparing(sl -> sl.getScannedAt()))
//                    .map(sl -> sl.getStaff().getFullName())
//                    .orElse("N/A");

            String status;
            if (k.isUsageExpired()) {
                status = "expired";
            } else if (!scanLogs.isEmpty()) {
                status = "used";
            } else {
                status = "unused";
            }

//            return Map.<String, Object>of(
//                    "keyCode", k.getKeyCode(),
//                    "passType", k.getDurationDays() != null ? k.getDurationDays() : 0,
//                    "generatedAt", k.getGeneratedAt() != null ? k.getGeneratedAt().toLocalDate().toString() : "",
//                    "firstScanAt", k.getFirstScanAt() != null ? k.getFirstScanAt().toLocalDate().toString() : null,
//                    "daysUsed", daysUsed,
//                    "status", status,
//                    "staff", lastStaff
//            );
                return Map.<String, Object>of(
                        "keyCode", k.getKeyCode(),
//                        "passType", k.getDurationDays() != null ? k.getDurationDays() : 0,
                        "generatedAt", k.getGeneratedAt() != null ? k.getGeneratedAt().toLocalDate().toString() : "",
                        "firstScanAt", k.getFirstScanAt() != null ? k.getFirstScanAt().toLocalDate().toString() : null,
                        "status", status
                );
        }).toList();

        return ResponseEntity.ok(Map.of("keys", dto));
    }

    /**
     * GET /api/moovpass/keys/center?centerId=
     * Lấy keys theo centerId (Center scope)
     */
    @Operation(summary = "Get MoovPass keys for a center")
    @GetMapping("/keys/center")
    public ResponseEntity<?> getKeysByCenter(@RequestParam Integer centerId) {
        var keys = moovPassKeyRepository.findWithScanLogsByCenterId(centerId);
        return ResponseEntity.ok(keys);
    }

    /**
     * GET /api/moovpass/keys/lookup?keyCode=
     * Tìm key theo mã — dùng cho admin verify
     */
    @Operation(summary = "Lookup a MoovPass key by code")
    @GetMapping("/keys/lookup")
    public ResponseEntity<?> lookupKey(@RequestParam String keyCode) {
        return moovPassKeyRepository.findByKeyCode(keyCode)
                .map(k -> ResponseEntity.ok((Object) k))
                .orElse(ResponseEntity.status(404).body(Map.of("error", "Key not found.")));
    }
}
