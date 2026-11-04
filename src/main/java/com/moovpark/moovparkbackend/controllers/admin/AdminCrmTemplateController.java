package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.TestTemplate;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.RenderedPreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.StarterPackResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateStats;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateVariable;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TestSent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Mẫu thư của CRM. Mọi nhân viên CRM xem và dùng được; chỉ MKT và admin soạn/sửa. */
@RestController
@RequestMapping("/api/admin/crm/templates")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "Mẫu thư")
public class AdminCrmTemplateController {


    private final CrmTemplateService templateService;
    private final CrmAccessGuard guard;

    /**
     * Web cũ gọi không kèm {@code page} và nhận mảng; web mới gửi {@code page} và nhận trang. Nhận cả
     * {@code kind=ONE_TO_ONE/CAMPAIGN} lẫn {@code kind=LETTER/NEWSLETTER} (khung) để bộ lọc theo từ ngữ của web chạy.
     */
    @Operation(summary = "[CRM] Danh sách template, lọc theo loại/khung/ngôn ngữ/nhóm/từ khoá/kho lưu trữ")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping
    public ResponseEntity<?> list(@RequestParam(required = false) String kind,
                                  @RequestParam(required = false) String layout,
                                  @RequestParam(required = false) String locale,
                                  @RequestParam(required = false) String groupKey,
                                  @RequestParam(required = false) String q,
                                  @RequestParam(required = false) Boolean archived,
                                  @RequestParam(required = false) Integer page,
                                  @RequestParam(defaultValue = "25") int size) {
        var filter = CrmTemplateService.parseFilter(kind, layout, locale, groupKey, q, archived);
        if (page == null) return ResponseEntity.ok(templateService.list(filter));
        PageResult<TemplateView> result = templateService.page(filter, page, size);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "[CRM] Danh sách biến dùng được trong mẫu, kèm nhóm/mô tả/ví dụ")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/variables")
    public ResponseEntity<List<TemplateVariable>> variables() {
        return ResponseEntity.ok(templateService.variables());
    }

    @Operation(summary = "[CRM] Số lần dùng một mẫu trong chiến dịch và thư 1:1")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}/stats")
    public ResponseEntity<TemplateStats> stats(@PathVariable Integer id) {
        return ResponseEntity.ok(templateService.stats(id));
    }

    @Operation(summary = "[CRM] Chi tiết một mẫu, kể cả đã lưu trữ, kèm stats")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}")
    public ResponseEntity<TemplateView> get(@PathVariable Integer id) {
        return ResponseEntity.ok(templateService.get(id));
    }

    @Operation(summary = "[MKT] Gửi thử mẫu tới email người bấm; không tạo thư/timeline")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/test")
    public ResponseEntity<TestSent> test(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                         @RequestBody(required = false) TestTemplate request) {
        return ResponseEntity.ok(templateService.sendTest(id, request, user.getId(), user.getEmail(), guard.scopeOf(user)));
    }

    @Operation(summary = "[MKT] Tạo template")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping
    public ResponseEntity<TemplateView> create(@AuthenticationPrincipal User user, @Valid @RequestBody SaveTemplate request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(templateService.create(request, user.getId()));
    }

    @Operation(summary = "[MKT] Cài bộ mẫu khởi đầu MoovPark (vi + en), bỏ qua mẫu đã có")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/starter-pack")
    public ResponseEntity<StarterPackResult> installStarterPack(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(templateService.installStarterPack(user.getId()));
    }

    @Operation(summary = "[MKT] Nhân bản template; bản gốc không đổi")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/duplicate")
    public ResponseEntity<TemplateView> duplicate(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(templateService.duplicate(id, user.getId()));
    }

    @Operation(summary = "[MKT] Sửa template")
    @PreAuthorize(CrmAccess.MARKETING)
    @PutMapping("/{id}")
    public ResponseEntity<TemplateView> update(@PathVariable Integer id, @Valid @RequestBody SaveTemplate request) {
        return ResponseEntity.ok(templateService.update(id, request));
    }

    @Operation(summary = "[MKT] Lưu trữ template (không xoá hẳn)")
    @PreAuthorize(CrmAccess.MARKETING)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> archive(@PathVariable Integer id) {
        templateService.archive(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[CRM] Xem trước thư đã điền biến (không gửi)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/preview")
    public ResponseEntity<RenderedPreview> preview(@AuthenticationPrincipal User user, @Valid @RequestBody PreviewTemplate request) {
        return ResponseEntity.ok(templateService.preview(request, user.getId(), guard.scopeOf(user)));
    }
}
