package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.DataDeletionRequestRequests.SubmitRequest;
import com.moovpark.moovparkbackend.dto.response.DataDeletionRequestResponses.Item;
import com.moovpark.moovparkbackend.models.DataDeletionRequest;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.DataDeletionRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * AppDataDeletionRequestController — [APP] Phụ huynh tự gửi yêu cầu "Right to
 * be Forgotten" cho con mình, thay vì phải email/gọi hotline như privacy
 * policy hiện đang hứa (xem dictionaries/main — "Yêu cầu xóa tài khoản của bạn").
 */
@RestController
@RequestMapping("/api/app/data-deletion-requests")
@RequiredArgsConstructor
@Tag(name = "App - Data Deletion Requests", description = "[APP] Right to be Forgotten — chỉ PARENT")
public class AppDataDeletionRequestController {

    private final DataDeletionRequestService requestService;

    @Operation(summary = "[APP] Phụ huynh gửi yêu cầu xoá dữ liệu 1 con")
    @PostMapping
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<Item> submit(@AuthenticationPrincipal User user, @Valid @RequestBody SubmitRequest body) {
        DataDeletionRequest saved = requestService.submit(user.getId(), body.studentId(), body.reason());
        return ResponseEntity.ok(toItem(saved));
    }

    @Operation(summary = "[APP] Phụ huynh rút yêu cầu xoá dữ liệu còn PENDING")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<Item> cancel(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return ResponseEntity.ok(toItem(requestService.cancel(user.getId(), id)));
    }

    @Operation(summary = "[APP] Lịch sử yêu cầu xoá dữ liệu của phụ huynh")
    @GetMapping
    @PreAuthorize("hasRole('PARENT')")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Item>> listMine(@AuthenticationPrincipal User user) {
        List<Item> items = requestService.listForParent(user.getId()).stream().map(this::toItem).toList();
        return ResponseEntity.ok(items);
    }

    private Item toItem(DataDeletionRequest r) {
        return new Item(
                r.getId(), r.getStudentId(),
                r.getStudent() != null ? r.getStudent().getFullName() : null,
                r.getRequestedByParentId(),
                r.getRequestedByParent() != null ? r.getRequestedByParent().getFullName() : null,
                r.getReason(), r.getStatus().name(),
                r.getCreatedAt(), r.getResolvedAt(), r.getResolvedByUserId(), r.getResolutionNote());
    }
}
