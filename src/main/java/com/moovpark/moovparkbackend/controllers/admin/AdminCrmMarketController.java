package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmMarketSettingsService;
import com.moovpark.moovparkbackend.services.crm.CrmMarketSettingsService.MarketRequest;
import com.moovpark.moovparkbackend.services.crm.CrmMarketSettingsService.MarketView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Màn Thị trường của CRM: múi giờ, giờ làm, ngày nghỉ, SLA, người gửi, pháp nhân báo giá từng nước.
 * Chỉ admin: sửa lịch một nước đổi hạn SLA, giờ gửi thông báo và chữ ký của mọi người ở nước đó.
 */
@RestController
@RequestMapping("/api/admin/crm/markets")
@RequiredArgsConstructor
@PreAuthorize(CrmAccess.ADMIN)
@Tag(name = "CRM email", description = "Thị trường: lịch làm việc, SLA, người gửi, pháp nhân từng nước")
public class AdminCrmMarketController {

    private final CrmMarketSettingsService service;

    @Operation(summary = "[CRM] Các thị trường đang chạy (cấu hình máy chủ + admin khai)")
    @GetMapping
    public List<MarketView> list() {
        return service.list();
    }

    @Operation(summary = "[CRM] Tạo hoặc thay thị trường của một nước (không áp dụng cho nước mặc định)")
    @PutMapping("/{country}")
    public MarketView save(@PathVariable String country, @RequestBody MarketRequest request,
                           @AuthenticationPrincipal User user) {
        return service.save(country, request, user.getId());
    }

    @Operation(summary = "[CRM] Xoá thị trường admin khai: nước về cấu hình máy chủ hoặc mặc định")
    @DeleteMapping("/{country}")
    public ResponseEntity<Void> remove(@PathVariable String country, @AuthenticationPrincipal User user) {
        service.remove(country, user.getId());
        return ResponseEntity.noContent().build();
    }
}
