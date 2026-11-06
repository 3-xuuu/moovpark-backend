package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.crm.CrmCommissionService;
import com.moovpark.moovparkbackend.services.crm.CrmCommissionService.Filter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * Hoa hồng sales (06/11).
 *
 * <p>WHY không nằm dưới {@code /api/admin/crm/**}: cổng URL đó chỉ mở cho 3 vai CRM (admin, sales, marketing), còn kế toán
 * là người xử lý chính ở đây. Route riêng khai trong {@code Endpoints.AUTHENTICATED_FALLBACK_ROUTES}; quyền từng thao tác
 * nằm ở {@code @PreAuthorize}, còn phạm vi từng dòng (nước của kế toán, dòng của chính sales) do service lọc.</p>
 */
@RestController
@RequestMapping("/api/admin/sales-commissions")
@RequiredArgsConstructor
@Tag(name = "Admin · Sales commissions", description = "Hoa hồng sales theo tiền đã thu")
public class AdminSalesCommissionController {

    private static final String VIEWERS = "hasAnyRole('SYSTEM_ADMIN','SYSTEM_ACCOUNTANT','SYSTEM_SALES')";
    private static final String MANAGERS = "hasAnyRole('SYSTEM_ADMIN','SYSTEM_ACCOUNTANT')";

    private final CrmCommissionService service;

    @Operation(summary = "Danh sách hoa hồng trong phạm vi người xem (sales: của mình; giám đốc: cả nước; kế toán: vùng kế toán)")
    @PreAuthorize(VIEWERS)
    @GetMapping
    public CrmCommissionService.PageResult list(@AuthenticationPrincipal User user,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) String country,
                                                @RequestParam(required = false) Integer ownerId,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return service.list(user, new Filter(status, country, ownerId, from, to), page, size);
    }

    @Operation(summary = "Tổng theo tiền tệ: doanh thu chốt, đã thu, hoa hồng dự kiến / chờ duyệt / đã duyệt / đã chi")
    @PreAuthorize(VIEWERS)
    @GetMapping("/totals")
    public List<CrmCommissionService.Totals> totals(@AuthenticationPrincipal User user,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) String country,
                                                    @RequestParam(required = false) Integer ownerId,
                                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.totals(user, new Filter(status, country, ownerId, from, to));
    }

    @Operation(summary = "Xuất CSV (tối đa 5.000 dòng) cho kế toán")
    @PreAuthorize(MANAGERS)
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@AuthenticationPrincipal User user,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String country,
                                         @RequestParam(required = false) Integer ownerId,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        byte[] body = service.exportCsv(user, new Filter(status, country, ownerId, from, to)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"sales-commissions.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    @Operation(summary = "Một dòng hoa hồng")
    @PreAuthorize(VIEWERS)
    @GetMapping("/{id}")
    public CrmCommissionService.Row get(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return service.get(user, id);
    }

    @Operation(summary = "Hoá đơn đã thanh toán của trung tâm để chọn làm căn cứ đã thu")
    @PreAuthorize(MANAGERS)
    @GetMapping("/{id}/invoice-candidates")
    public List<CrmCommissionService.InvoiceCandidate> invoiceCandidates(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return service.invoiceCandidates(user, id);
    }

    @Operation(summary = "Xác nhận tiền đã thu (theo hoá đơn hoặc nhập tay kèm ghi chú)")
    @PreAuthorize(MANAGERS)
    @PostMapping("/{id}/collect")
    public CrmCommissionService.Row collect(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                            @RequestBody CrmCommissionService.Collect request) {
        return service.collect(user, id, request);
    }

    @Operation(summary = "Sửa % hoa hồng của deal này (bắt buộc lý do)")
    @PreAuthorize(MANAGERS)
    @PatchMapping("/{id}/percent")
    public CrmCommissionService.Row percent(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                            @RequestBody CrmCommissionService.ChangePercent request) {
        return service.changePercent(user, id, request);
    }

    @Operation(summary = "Duyệt hoa hồng (không tự duyệt của mình)")
    @PreAuthorize(MANAGERS)
    @PostMapping("/{id}/approve")
    public CrmCommissionService.Row approve(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return service.approve(user, id);
    }

    @Operation(summary = "Đánh dấu đã chi (kèm số phiếu chi)")
    @PreAuthorize(MANAGERS)
    @PostMapping("/{id}/pay")
    public CrmCommissionService.Row pay(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                        @RequestBody CrmCommissionService.Pay request) {
        return service.pay(user, id, request);
    }

    @Operation(summary = "Bảng % hoa hồng")
    @PreAuthorize(MANAGERS)
    @GetMapping("/policies")
    public List<CrmCommissionService.Policy> policies() {
        return service.policies();
    }

    @Operation(summary = "Thêm/sửa một mức % (theo nước, sales, loại deal, ngày hiệu lực)")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @PostMapping("/policies")
    public CrmCommissionService.Policy savePolicy(@AuthenticationPrincipal User user,
                                                  @RequestBody CrmCommissionService.PolicyInput request) {
        return service.savePolicy(user, request);
    }

    @Operation(summary = "Xoá một mức %")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @DeleteMapping("/policies/{id}")
    public ResponseEntity<Void> deletePolicy(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        service.deletePolicy(user, id);
        return ResponseEntity.noContent().build();
    }
}
