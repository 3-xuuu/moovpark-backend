package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.SystemSalesRequests.CreateSystemSales;
import com.moovpark.moovparkbackend.dto.response.SystemSalesResponses.SystemSalesItem;
import com.moovpark.moovparkbackend.services.impl.SystemSalesService;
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
 * Quản lý tài khoản Sales hệ thống — CHỈ SYSTEM_ADMIN. Mirror AdminSystemAccountantController.
 *
 * WHY chỉ SYSTEM_ADMIN tạo được sales hệ thống (không phải SYSTEM_SALES)?
 *   Tránh leo thang quyền — cùng lý do với accountant: 1 tài khoản sales bị lộ
 *   không được phép tự nhân bản. Tạo tài khoản nội bộ là quyền của admin gốc.
 */
@RestController
@RequestMapping("/api/admin/system-sales")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin · System Sales", description = "Quản lý sales hệ thống (SYSTEM_ADMIN only)")
public class AdminSystemSalesController {

    private final SystemSalesService service;

    @Operation(summary = "Danh sách sales hệ thống")
    @GetMapping
    public ResponseEntity<List<SystemSalesItem>> list() {
        return ResponseEntity.ok(service.list());
    }

    @Operation(summary = "Tạo tài khoản sales hệ thống (gửi mật khẩu qua email)")
    @PostMapping
    public ResponseEntity<SystemSalesItem> create(@Valid @RequestBody CreateSystemSales request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @Operation(summary = "Bật/tắt tài khoản sales hệ thống")
    @PatchMapping("/{id}/toggle-active")
    public ResponseEntity<SystemSalesItem> toggleActive(@PathVariable Integer id) {
        return ResponseEntity.ok(service.toggleActive(id));
    }
}
