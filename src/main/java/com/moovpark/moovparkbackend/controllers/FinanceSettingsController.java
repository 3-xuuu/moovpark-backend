package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Cấu hình tài chính cấp root (COLLECTION_HUB_PLAN đợt B). GET mở cho mọi role tenant
 * (FE cần {@code callerCanConfirm} để ẩn/hiện nút), PUT chỉ chủ trung tâm.
 * Route: {@code Endpoints.FINANCE_SETTINGS_ROUTES}.
 */
@RestController
@RequestMapping("/api/partner/finance-settings")
@RequiredArgsConstructor
@Tag(name = "Partner - Finance Settings", description = "Who may confirm incoming payments")
public class FinanceSettingsController {

    private final FinanceSettingsService financeSettingsService;
    private final CallerContextService callerContextService;

    public record FinanceSettingsResponse(List<StaffRole> confirmRoles, boolean callerCanConfirm,
                                          boolean callerCanEdit) {}

    public record UpdateFinanceSettingsRequest(List<StaffRole> confirmRoles) {}

    @Operation(summary = "Settings hiệu lực của cây + caller có được xác nhận tiền không")
    @GetMapping
    public ResponseEntity<FinanceSettingsResponse> get(@AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        FinanceSettings s = financeSettingsService.getForTree(ctx.partnerId());
        return ResponseEntity.ok(new FinanceSettingsResponse(
                s.effectiveConfirmRoles(),
                financeSettingsService.canConfirmPayments(user),
                ctx.isRootOwner()));
    }

    @Operation(summary = "Root cập nhật role được xác nhận tiền")
    @PutMapping
    public ResponseEntity<FinanceSettingsResponse> update(
            @RequestBody UpdateFinanceSettingsRequest request,
            @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isRootOwner()) {
            throw new ForbiddenException("Only the root centre owner may change finance settings.");
        }
        FinanceSettings s = financeSettingsService.updateConfirmRoles(ctx.partnerId(), request.confirmRoles());
        return ResponseEntity.ok(new FinanceSettingsResponse(s.effectiveConfirmRoles(), true, true));
    }
}
