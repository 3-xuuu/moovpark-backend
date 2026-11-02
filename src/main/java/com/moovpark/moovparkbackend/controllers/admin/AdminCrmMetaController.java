package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmConfigView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmMeView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmUserView;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmMetaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Siêu dữ liệu của CRM cho web: cấu hình, người đang đăng nhập, danh bạ nhân viên. Chỉ đọc, mọi nhân viên CRM. */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@PreAuthorize(CrmAccess.ALL_CRM)
@Tag(name = "CRM email", description = "Cấu hình, người dùng hiện tại và danh bạ nhân viên CRM")
public class AdminCrmMetaController {

    private final CrmMetaService metaService;

    @Operation(summary = "[CRM] Cấu hình: múi giờ, giai đoạn + xác suất + số ngày nguội, hạn mức, cờ tính năng")
    @GetMapping("/config")
    public CrmConfigView config() {
        return metaService.config();
    }

    @Operation(summary = "[CRM] Tôi là ai và được làm gì trong CRM")
    @GetMapping("/me")
    public CrmMeView me(@AuthenticationPrincipal User user) {
        return metaService.me(user);
    }

    @Operation(summary = "[CRM] Danh bạ nhân viên CRM đang hoạt động (để chọn người phụ trách)")
    @GetMapping("/users")
    public List<CrmUserView> users(@org.springframework.web.bind.annotation.RequestParam(required = false) String country) {
        return metaService.users(country);
    }
}
