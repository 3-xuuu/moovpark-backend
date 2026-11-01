package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.SavedFilter;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SavedViewItem;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.crm.CrmSavedViewService;
import com.moovpark.moovparkbackend.security.CrmAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Bộ lọc khách đã lưu của người dùng hiện tại. Mọi role CRM dùng được; mỗi người chỉ thấy của mình. */
@RestController
@RequestMapping("/api/admin/crm/views")
@RequiredArgsConstructor
@PreAuthorize(CrmAccess.ALL_CRM)
@Tag(name = "CRM email", description = "Bộ lọc khách đã lưu")
public class AdminCrmViewController {

    public record SaveView(@NotBlank @Size(max = 120) String name, @NotNull @Valid SavedFilter filter, Boolean shared) {}

    private final CrmSavedViewService service;

    @Operation(summary = "[CRM] Bộ lọc đã lưu của tôi và bộ lọc đồng nghiệp chia sẻ")
    @GetMapping
    public ResponseEntity<List<SavedViewItem>> list(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.list(user.getId()));
    }

    @Operation(summary = "[CRM] Lưu bộ lọc hiện tại")
    @PostMapping
    public ResponseEntity<SavedViewItem> create(@AuthenticationPrincipal User user, @Valid @RequestBody SaveView request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(user.getId(), request.name(), request.filter(), Boolean.TRUE.equals(request.shared())));
    }

    @Operation(summary = "[CRM] Sửa bộ lọc đã lưu của tôi (tên, bộ lọc, chia sẻ)")
    @PutMapping("/{id}")
    public ResponseEntity<SavedViewItem> update(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                @Valid @RequestBody SaveView request) {
        return ResponseEntity.ok(service.update(user.getId(), id, request.name(), request.filter(), Boolean.TRUE.equals(request.shared())));
    }

    @Operation(summary = "[CRM] Xoá bộ lọc đã lưu của tôi")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        service.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
