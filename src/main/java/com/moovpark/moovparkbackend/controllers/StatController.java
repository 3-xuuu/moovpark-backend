package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.Stat;
import com.moovpark.moovparkbackend.services.StatService;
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
@Tag(name = "Stat", description = "Quan ly KPI counter hien thi tren landing page")
public class StatController {

    private final StatService statService;

    @Operation(summary = "[PUBLIC] Lay danh sach stats cua Partner (localized)")
    @GetMapping("/public/stats/{partnerId}")
    public ResponseEntity<?> getPublicStats(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(statService.getPublicStats(partnerId, resolved));
    }

    @Operation(summary = "[ADMIN] Lay tat ca stats cua Partner")
    @GetMapping("/stats/by-partner/{partnerId}")
    public ResponseEntity<?> getAdminStats(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(statService.getAdminStats(partnerId));
    }

    @Operation(summary = "[ADMIN] Tao stat moi")
    @PostMapping("/stats")
    public ResponseEntity<?> createStat(@RequestBody Stat stat) {
        return ResponseEntity.ok(statService.createStat(stat));
    }

    @Operation(summary = "[ADMIN] Cap nhat stat")
    @PutMapping("/stats/{id}")
    public ResponseEntity<?> updateStat(@PathVariable Integer id, @RequestBody Stat stat) {
        return ResponseEntity.ok(statService.updateStat(id, stat));
    }

    @Operation(summary = "[ADMIN] Xoa stat")
    @DeleteMapping("/stats/{id}")
    public ResponseEntity<?> deleteStat(@PathVariable Integer id) {
        statService.deleteStat(id);
        return ResponseEntity.ok().build();
    }
}
