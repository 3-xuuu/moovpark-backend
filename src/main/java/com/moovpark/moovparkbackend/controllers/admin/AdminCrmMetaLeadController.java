package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmMetaLeadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Vận hành Meta Lead Ads của page Moov (Phase E1): xem trạng thái và đăng ký field {@code leadgen}.
 *
 * <p>Chỉ admin: page-token là bí mật cấp App và thao tác subscribe đổi cấu hình webhook của page thật. Status không bao
 * giờ trả token hay nguyên id page.</p>
 */
@RestController
@RequestMapping("/api/admin/crm/meta")
@RequiredArgsConstructor
@PreAuthorize(CrmAccess.ADMIN)
@Tag(name = "CRM email", description = "Meta Lead Ads của page Moov")
public class AdminCrmMetaLeadController {

    private final CrmMetaLeadService metaLeadService;

    @Operation(summary = "[ADMIN] Trạng thái Meta Lead Ads: đã cấu hình, page id che, lead gần nhất, số lead 24h, lỗi cuối")
    @GetMapping("/status")
    public CrmMetaLeadService.Status status() {
        return metaLeadService.status();
    }

    @Operation(summary = "[ADMIN] Đăng ký webhook field leadgen cho page Moov (audit, không trả token)")
    @PostMapping("/subscribe")
    public CrmMetaLeadService.Status subscribe(@AuthenticationPrincipal User user) {
        return metaLeadService.subscribe(user.getId());
    }
}
