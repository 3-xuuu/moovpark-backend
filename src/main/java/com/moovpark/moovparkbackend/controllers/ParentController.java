package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.UpdateParentRequest;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.services.ParentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * ParentController — Parent profile endpoints cho mobile app.
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 *
 * <p>WHY tách ParentController riêng thay vì gộp vào StudentController:
 * Parent và Student là 2 resource độc lập (khác bảng DB, khác lifecycle).
 * Gộp sẽ vi phạm Single Responsibility Principle.</p>
 *
 * <p>Các endpoint cross-resource như "schedules của parent", "students của parent",
 * "teachers của parent" KHÔNG đặt ở đây — chúng thuộc về ScheduleController,
 * StudentController, TeacherController tương ứng (REST resource-oriented).</p>
 */
@RestController
@RequestMapping("/api/app/parents")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "App - Parents", description = "Parent profile — [APP] only")
public class ParentController {

    private final ParentService parentService;
    private final ParentRepository parentRepository;

    /**
     * [APP] Lấy thông tin Parent theo username đăng nhập.
     * <p>WHY dùng /by-username thay vì /me: hiện mobile chưa có JWT claim parse
     * tự động từ Authorization header (đang dùng staticToken). Khi migration
     * sang JWT thật sẽ đổi sang {@code GET /api/app/parents/me}.</p>
     */
    @Operation(summary = "[APP] Get parent profile by username")
    @GetMapping("/by-username/{username}")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> getByUsername(@PathVariable String username,
                                           @AuthenticationPrincipal User user) {
        if (user == null || !user.getUsername().equalsIgnoreCase(username)) {
            throw new ForbiddenException("Parents may only view their own profile.");
        }
        return parentService.findByUsername(user.getUsername())
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(404).body(Map.of(
                        "success", false,
                        "message", "Parent not found"
                )));
    }

    /**
     * [APP] Cập nhật profile Parent (partial — chỉ gửi field muốn đổi).
     * <p>WHY dùng PUT + partial body: giữ đúng chuẩn RESTful (PUT cho update
     * full resource) nhưng cho phép client bỏ qua field null để giảm payload.
     * Nếu muốn strict PATCH sẽ đổi annotation @PatchMapping sau — hiện tại
     * giữ PUT để tương thích với behavior .NET cũ của mobile.</p>
     */
    /**
     * [APP] Lấy danh sách học sinh (con) của 1 Parent.
     * <p>WHY sub-resource URL {@code /{id}/students}: đúng REST convention
     * cho quan hệ cha–con (Parent "sở hữu" Student list). Endpoint thay thế
     * cho {@code /api/Kidsmoov/students/by-parent} cũ của .NET.</p>
     * <p>WHY không đặt ở StudentController: {@code /api/partner/students} phục vụ
     * web portal với logic quản lý (search/assign/withdraw) — khác audience/scope.</p>
     */
    @Operation(summary = "[APP] Get students (children) of a parent")
    @GetMapping("/{id}/students")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> getStudentsByParent(@PathVariable Integer id,
                                                 @AuthenticationPrincipal User user) {
        Integer selfId = requireSelf(user, id);
        var students = parentService.listStudentsByParent(selfId);
        return ResponseEntity.ok(students);
    }

    @Operation(summary = "[APP] Update parent profile (partial update)")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> updateProfile(@PathVariable Integer id,
                                           @Valid @RequestBody UpdateParentRequest request,
                                           @AuthenticationPrincipal User user) {
        Integer selfId = requireSelf(user, id);
        try {
            var dto = parentService.updateProfile(
                    selfId,
                    request.fullName(),
                    request.phone(),
                    request.email(),
                    request.address(),
                    request.preferredLang()
            );
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Parent profile updated successfully",
                    "data", dto
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of(
                    "success", false,
                    "message", ex.getMessage()
            ));
        }
    }

    private Integer requireSelf(User user, Integer requestedParentId) {
        Integer selfId = parentRepository.findByUserId(user.getId())
                .map(parent -> parent.getId())
                .orElseThrow(() -> new ForbiddenException("Only parents may access parent profiles."));
        if (!selfId.equals(requestedParentId)) {
            throw new ForbiddenException("Parents may only access their own profile.");
        }
        return selfId;
    }
}
