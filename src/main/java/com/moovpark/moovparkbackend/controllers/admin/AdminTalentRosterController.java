package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.AdminItem;
import com.moovpark.moovparkbackend.models.enums.TalentRosterStatus;
import com.moovpark.moovparkbackend.services.talent.TalentRosterAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Nhật ký mời / đồng ý đăng hộ cho admin hệ thống, chỉ đọc. Dưới /api/admin/talent/** nên đã thuộc Endpoints.SYSTEM_ADMIN_ROUTES.
 * Không có email gia sư; tên gia sư rút gọn như trang công khai.
 */
@RestController
@RequestMapping("/api/admin/talent/roster")
@RequiredArgsConstructor
@Tag(name = "Admin Talent Roster", description = "Nhật ký mời và đồng ý đăng hộ (chỉ đọc)")
public class AdminTalentRosterController {

    private final TalentRosterAdminService service;

    @Operation(summary = "Danh sách dòng đăng hộ, lọc theo trạng thái, mới nhất trước")
    @GetMapping
    public ResponseEntity<Page<AdminItem>> list(@RequestParam(required = false) TalentRosterStatus status, Pageable pageable) {
        return ResponseEntity.ok(service.list(status, pageable));
    }
}
