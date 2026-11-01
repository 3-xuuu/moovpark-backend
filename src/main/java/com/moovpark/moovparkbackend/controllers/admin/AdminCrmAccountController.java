package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.ChangeDealStage;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.ChangeLifecycle;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.UpdateDeal;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.AccountDetail;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.BackfillResult;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.DealDetail;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactDetail;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmAccountBackfill;
import com.moovpark.moovparkbackend.services.crm.CrmAccountDetailService;
import com.moovpark.moovparkbackend.services.crm.CrmContactService;
import com.moovpark.moovparkbackend.services.crm.CrmDealService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Account (trung tâm) và Deal (cơ hội bán), Phase B. Cổng URL {@code /api/admin/crm/**} đã chỉ cho 3 role hệ thống; ở đây
 * {@code @PreAuthorize} phân nhỏ (đọc: mọi nhân viên CRM, ghi deal: sales) và mọi route có id đi qua
 * {@link CrmAccessGuard}: ngoài phạm vi trả 404, không phải 403, để không lộ id nào tồn tại.
 */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM account & deal", description = "Trung tâm, cơ hội bán, vòng đời khách — nội bộ Moov")
public class AdminCrmAccountController {

    private final CrmAccountDetailService accountDetailService;
    private final CrmDealService dealService;
    private final CrmContactService contactService;
    private final CrmAccountBackfill backfill;
    private final CrmAccessGuard guard;

    @Operation(summary = "Hồ sơ trung tâm: người liên hệ, deal, MoovOS, Talent")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/accounts/{id}")
    public ResponseEntity<AccountDetail> account(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return ResponseEntity.ok(accountDetailService.detail(guard.requireAccount(id, user), guard.scopeOf(user)));
    }

    @Operation(summary = "[SALES] Tạo deal cho trung tâm")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/accounts/{id}/deals")
    public ResponseEntity<DealDetail> createDeal(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                 @Valid @RequestBody CreateDeal request) {
        var account = guard.requireAccount(id, user);
        // Người liên hệ chính phải là khách người này được SỬA (thấy được và chưa bị xoá): thấy trung tâm nhờ một khách của
        // mình không cho quyền động vào khách của đồng nghiệp.
        if (request.primaryContactId() != null) guard.requireWritable(request.primaryContactId(), user);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(dealService.create(account, request, user.getId(), guard.scopeOf(user)));
    }

    @Operation(summary = "Chi tiết deal và lịch sử giai đoạn")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/deals/{id}")
    public ResponseEntity<DealDetail> deal(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return ResponseEntity.ok(dealService.detail(guard.requireDeal(id, user)));
    }

    @Operation(summary = "[SALES] Sửa giá trị và ngày dự kiến chốt")
    @PreAuthorize(CrmAccess.SALES)
    @PatchMapping("/deals/{id}")
    public ResponseEntity<DealDetail> updateDeal(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                 @Valid @RequestBody UpdateDeal request) {
        return ResponseEntity.ok(dealService.update(guard.requireDeal(id, user), request));
    }

    @Operation(summary = "[SALES] Đổi giai đoạn deal (LOST bắt buộc có mã lý do; expectedStage chặn kéo thả đè nhau)")
    @PreAuthorize(CrmAccess.SALES)
    @PatchMapping("/deals/{id}/stage")
    public ResponseEntity<DealDetail> changeDealStage(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                      @Valid @RequestBody ChangeDealStage request) {
        guard.requireDeal(id, user);
        return ResponseEntity.ok(dealService.changeStage(id, request, user.getId()));
    }

    @Operation(summary = "Đặt vòng đời của khách (MQL, DISQUALIFIED, hạ cấp) bằng tay")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PatchMapping("/contacts/{id}/lifecycle")
    public ResponseEntity<ContactDetail> changeLifecycle(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                         @Valid @RequestBody ChangeLifecycle request) {
        guard.requireWritable(id, user);
        return ResponseEntity.ok(contactService.changeLifecycle(id, request.lifecycle(), user.getId()));
    }

    @Operation(summary = "[ADMIN] Dựng account và deal cho khách cũ. Mặc định dry-run: chỉ in số sẽ tạo")
    @PreAuthorize(CrmAccess.ADMIN)
    @PostMapping("/accounts/backfill")
    public ResponseEntity<BackfillResult> backfill(@AuthenticationPrincipal User user,
                                                   @RequestParam(defaultValue = "true") boolean dryRun) {
        return ResponseEntity.ok(backfill.run(dryRun, user.getId()));
    }
}
