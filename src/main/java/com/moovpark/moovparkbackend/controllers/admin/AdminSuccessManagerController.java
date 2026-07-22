package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.SuccessManager;
import com.moovpark.moovparkbackend.repositories.SuccessManagerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Read-only CSM cũ — mục 10 kế hoạch portal.
 *
 * GỘP CSM VÀO SALES (PORTAL_SALES_TERRITORY_PLAN.md mục B2): gán "người đồng hành"
 * giờ đi qua {@code PATCH /admin/investments/{id}/assigned-sales}, không tạo
 * SuccessManager mới nữa. Endpoint tạo/sửa/xoá đã BỎ; giữ GET để hồ sơ cũ còn
 * successManagerId vẫn tra được tên hiển thị (không drop bảng/cột).
 */
@RestController
@RequestMapping("/api/admin/success-managers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminSuccessManagerController {

    private final SuccessManagerRepository repository;

    @GetMapping
    public ResponseEntity<List<SuccessManager>> list() {
        return ResponseEntity.ok(repository.findAll());
    }
}
