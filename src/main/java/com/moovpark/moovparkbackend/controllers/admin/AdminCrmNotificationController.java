package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmExternalNotifier;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Trạng thái kênh thông báo ngoài (Slack/Teams): admin xem đã bật và đã cấu hình webhook chưa. */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "Thông báo ngoài")
public class AdminCrmNotificationController {

    private final CrmExternalNotifier notifier;

    @Operation(summary = "[ADMIN] Trạng thái webhook thông báo ngoài (không trả URL)")
    @PreAuthorize(CrmAccess.ADMIN)
    @GetMapping("/notifications/external/status")
    public CrmExternalNotifier.Status status() {
        return notifier.status();
    }
}
