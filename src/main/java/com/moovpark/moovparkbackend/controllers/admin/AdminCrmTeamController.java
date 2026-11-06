package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmTeamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Màn "Đội của tôi" (06/11) cho giám đốc nước và HQ.
 *
 * <p>WHY nằm dưới {@code /api/admin/crm/**}: hưởng sẵn cổng URL của CRM (admin, sales, marketing), không phải khai thêm
 * route. {@code CrmAccess.SALES} chỉ là cổng thô; service kiểm "giám đốc của đúng nước đó" cho từng thao tác, sales thường
 * nhận 403 ở mọi route.</p>
 */
@RestController
@RequestMapping("/api/admin/crm/team")
@RequiredArgsConstructor
@Tag(name = "CRM team", description = "Giám đốc nước quản nhân viên sales và xem tổng quan đội")
public class AdminCrmTeamController {

    private final CrmTeamService teamService;

    @Operation(summary = "[CRM] Nhân viên sales của các nước tôi quản")
    @PreAuthorize(CrmAccess.SALES)
    @GetMapping("/members")
    public List<CrmTeamService.Member> members(@AuthenticationPrincipal User user, @RequestParam(required = false) String country) {
        return teamService.members(user, country);
    }

    @Operation(summary = "[CRM] Tạo tài khoản sales ở nước tôi quản (kèm tỉnh phụ trách)")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/members")
    public ResponseEntity<CrmTeamService.Member> create(@AuthenticationPrincipal User user,
                                                        @RequestBody CrmTeamService.CreateMember request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teamService.create(user, request));
    }

    @Operation(summary = "[CRM] Khoá nhân viên và bàn giao khách, deal, việc, tỉnh cho người khác")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/members/{userId}/lock")
    public CrmTeamService.LockResult lock(@AuthenticationPrincipal User user, @PathVariable Integer userId,
                                          @RequestBody(required = false) CrmTeamService.LockMember request) {
        return teamService.lock(user, userId, request);
    }

    @Operation(summary = "[CRM] Mở lại tài khoản nhân viên")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/members/{userId}/unlock")
    public CrmTeamService.Member unlock(@AuthenticationPrincipal User user, @PathVariable Integer userId) {
        return teamService.unlock(user, userId);
    }

    @Operation(summary = "[CRM] Gửi mật khẩu tạm mới tới email của nhân viên")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/members/{userId}/reset-password")
    public ResponseEntity<Void> resetPassword(@AuthenticationPrincipal User user, @PathVariable Integer userId) {
        teamService.resetPassword(user, userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[CRM] Tổng quan đội theo từng sales: lead, SLA, hoạt động, phễu, doanh thu, hoa hồng")
    @PreAuthorize(CrmAccess.SALES)
    @GetMapping("/overview")
    public CrmTeamService.Overview overview(@AuthenticationPrincipal User user,
                                            @RequestParam(required = false) String country,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return teamService.overview(user, country, from, to);
    }
}
