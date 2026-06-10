package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.SystemAccountantRequests.CreateSystemAccountant;
import com.moovpark.moovparkbackend.dto.response.SystemAccountantResponses.SystemAccountantItem;
import com.moovpark.moovparkbackend.services.impl.SystemAccountantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Quản lý tài khoản Kế toán hệ thống — CHỈ SYSTEM_ADMIN.
 *
 * WHY chỉ SYSTEM_ADMIN tạo được kế toán hệ thống (không phải SYSTEM_ACCOUNTANT)?
 *   Tránh leo thang quyền: nếu kế toán tự tạo kế toán khác → 1 tài khoản bị lộ
 *   có thể nhân bản vô hạn. Tạo tài khoản nội bộ là quyền của admin gốc.
 */
@RestController
@RequestMapping("/api/admin/system-accountants")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin · System Accountants", description = "Quản lý kế toán hệ thống (SYSTEM_ADMIN only)")
public class AdminSystemAccountantController {

    private final SystemAccountantService service;

    @Operation(summary = "Danh sách kế toán hệ thống")
    @GetMapping
    public ResponseEntity<List<SystemAccountantItem>> list() {
        return ResponseEntity.ok(service.list());
    }

    @Operation(summary = "Tạo tài khoản kế toán hệ thống (gửi mật khẩu qua email)")
    @PostMapping
    public ResponseEntity<SystemAccountantItem> create(@Valid @RequestBody CreateSystemAccountant request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @Operation(summary = "Bật/tắt tài khoản kế toán hệ thống")
    @PatchMapping("/{id}/toggle-active")
    public ResponseEntity<SystemAccountantItem> toggleActive(@PathVariable Integer id) {
        return ResponseEntity.ok(service.toggleActive(id));
    }
}
