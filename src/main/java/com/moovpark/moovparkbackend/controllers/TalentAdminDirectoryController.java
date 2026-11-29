package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.talent.TalentAdminDirectoryService;
import com.moovpark.moovparkbackend.services.talent.TalentAdminDirectoryService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Danh sách chi tiết Talent cho SYSTEM_ADMIN. Nằm dưới {@code /api/admin/talent/**} (Endpoints.SYSTEM_ADMIN_ROUTES),
 * nên mọi route ở đây đã bị chặn theo vai trò. Chỉ đọc, không trả dữ liệu liên hệ.
 */
@RestController
@RequestMapping("/api/admin/talent/directory")
@RequiredArgsConstructor
@Tag(name = "Talent admin directory", description = "Danh sách và chi tiết tài khoản Lite, gia sư, lớp phụ huynh, sổ Credits")
public class TalentAdminDirectoryController {

    private final TalentAdminDirectoryService service;

    @Operation(summary = "[ADMIN] Danh sách tài khoản Talent Lite")
    @GetMapping("/lites")
    public ResponseEntity<PageOf<LiteRow>> lites(@RequestParam(required = false) String q, @RequestParam(required = false) String state,
                                                 @RequestParam(required = false) String orgType, @RequestParam(required = false) Integer page,
                                                 @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(service.lites(q, state, orgType, page, size));
    }

    @Operation(summary = "[ADMIN] Chi tiết một tài khoản Talent Lite")
    @GetMapping("/lites/{id}")
    public ResponseEntity<LiteDetail> lite(@PathVariable int id) {
        return ResponseEntity.ok(service.lite(id));
    }

    @Operation(summary = "[ADMIN] Danh sách hồ sơ gia sư Talent")
    @GetMapping("/tutors")
    public ResponseEntity<PageOf<TutorRow>> tutors(@RequestParam(required = false) String q, @RequestParam(required = false) String identity,
                                                   @RequestParam(required = false) String publicProfile, @RequestParam(required = false) Integer page,
                                                   @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(service.tutors(q, identity, publicProfile, page, size));
    }

    @Operation(summary = "[ADMIN] Chi tiết một hồ sơ gia sư Talent")
    @GetMapping("/tutors/{id}")
    public ResponseEntity<TutorDetail> tutor(@PathVariable int id) {
        return ResponseEntity.ok(service.tutor(id));
    }

    @Operation(summary = "[ADMIN] Danh sách lớp phụ huynh đăng")
    @GetMapping("/classes")
    public ResponseEntity<PageOf<ClassRow>> classes(@RequestParam(required = false) String q, @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(service.classes(q, status, page, size));
    }

    @Operation(summary = "[ADMIN] Chi tiết một lớp phụ huynh đăng")
    @GetMapping("/classes/{id}")
    public ResponseEntity<ClassDetail> talentClass(@PathVariable int id) {
        return ResponseEntity.ok(service.talentClass(id));
    }

    @Operation(summary = "[ADMIN] Sổ Credits toàn hệ thống")
    @GetMapping("/ledger")
    public ResponseEntity<PageOf<LedgerRow>> ledger(@RequestParam(required = false) String q, @RequestParam(required = false) String entryType,
                                                    @RequestParam(required = false) String currency, @RequestParam(required = false) Integer page,
                                                    @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(service.ledger(q, entryType, currency, page, size));
    }
}
