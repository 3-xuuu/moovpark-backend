package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.SystemSalesRequests.CreateSystemSales;
import com.moovpark.moovparkbackend.dto.response.SystemSalesResponses.SystemSalesItem;
import com.moovpark.moovparkbackend.services.impl.SystemMarketingService;
import com.moovpark.moovparkbackend.security.CrmAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Tài khoản Marketing hệ thống (người dùng CRM email) — CHỈ SYSTEM_ADMIN tạo và khoá.
 *
 * <p>WHY nằm dưới {@code /api/admin/crm/**}: đã có cổng URL của CRM (3 role hệ thống); {@code @PreAuthorize}
 * thu hẹp còn SYSTEM_ADMIN. Cùng lý do với tài khoản sales: một tài khoản MKT bị lộ không được tự nhân bản.</p>
 */
@RestController
@RequestMapping("/api/admin/crm/marketing-staff")
@RequiredArgsConstructor
@PreAuthorize(CrmAccess.ADMIN)
@Tag(name = "CRM email", description = "Tài khoản marketing hệ thống (SYSTEM_ADMIN only)")
public class AdminCrmStaffController {

    private final SystemMarketingService service;

    @Operation(summary = "Danh sách marketing hệ thống")
    @GetMapping
    public ResponseEntity<List<SystemSalesItem>> list() {
        return ResponseEntity.ok(service.list());
    }

    @Operation(summary = "Tạo tài khoản marketing hệ thống (gửi mật khẩu qua email)")
    @PostMapping
    public ResponseEntity<SystemSalesItem> create(@Valid @RequestBody CreateSystemSales request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @Operation(summary = "Bật/tắt tài khoản marketing hệ thống")
    @PatchMapping("/{id}/toggle-active")
    public ResponseEntity<SystemSalesItem> toggleActive(@PathVariable Integer id) {
        return ResponseEntity.ok(service.toggleActive(id));
    }
}
