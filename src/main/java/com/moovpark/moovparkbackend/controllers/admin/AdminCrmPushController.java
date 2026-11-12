package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmPushService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Web Push cho nhân viên CRM: lấy khoá công khai, đăng ký/huỷ trình duyệt. */
@RestController
@RequestMapping("/api/admin/crm/push")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "Thông báo trình duyệt")
public class AdminCrmPushController {

    private final CrmPushService pushService;

    public record SubscriptionRequest(@NotBlank @Size(max = 4000) String endpoint,
                                      @NotBlank @Size(max = 200) String p256dh,
                                      @NotBlank @Size(max = 100) String auth) {
    }

    public record UnsubscribeRequest(@NotBlank @Size(max = 4000) String endpoint) {
    }

    @Operation(summary = "[CRM] Trạng thái Web Push và khoá công khai VAPID")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/status")
    public CrmPushService.Status status(@AuthenticationPrincipal User user) {
        return pushService.status(user.getId());
    }

    @Operation(summary = "[CRM] Đăng ký trình duyệt nhận thông báo")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/subscriptions")
    public ResponseEntity<Void> subscribe(@AuthenticationPrincipal User user, @Valid @RequestBody SubscriptionRequest request,
                                          @RequestHeader(value = "User-Agent", required = false) String userAgent) {
        pushService.subscribe(user.getId(), request.endpoint(), request.p256dh(), request.auth(), userAgent);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[CRM] Huỷ đăng ký trình duyệt hiện tại")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @DeleteMapping("/subscriptions")
    public ResponseEntity<Void> unsubscribe(@AuthenticationPrincipal User user, @Valid @RequestBody UnsubscribeRequest request) {
        pushService.unsubscribe(user.getId(), request.endpoint());
        return ResponseEntity.noContent().build();
    }
}
