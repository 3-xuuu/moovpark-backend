package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Quản lý lãnh thổ nhân sự (sales + accountant + marketing) — mỗi người ↔ multi quốc gia — chỉ
 * SYSTEM_ADMIN. Xem PORTAL_FLOW_HARDENING_PLAN.md mục P1.
 *
 * <p>Marketing chỉ được lưu vùng ở bước này; CRM mới dùng vùng đó để giới hạn dữ liệu từ Phase A
 * (docs/CRM_EMAIL_PLAN.md).</p>
 */
@RestController
@RequestMapping("/api/admin/staff-territories")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminStaffTerritoryController {

    private static final Set<String> ALLOWED_ROLES = Set.of("SYSTEM_SALES", "SYSTEM_ACCOUNTANT", "SYSTEM_MARKETING");

    /**
     * Mã nước hợp lệ (ISO 3166-1 alpha-2). WHY kiểm: country là chữ tự do, gõ "VNM" hay "XX" sẽ tạo vùng không
     * khớp khách nào mà không báo lỗi, dẫn tới lead không bao giờ được chia cho người đó.
     */
    private static final Set<String> ISO_COUNTRIES = Set.of(Locale.getISOCountries());

    private final StaffTerritoryRepository territoryRepository;
    private final UserRepository userRepository;
    private final com.moovpark.moovparkbackend.services.StaffTerritoryService territoryService;

    public record TerritoryItem(Long userId, String staffName, String staffEmail, String country, String role, boolean isManager) {}

    @GetMapping
    public ResponseEntity<List<TerritoryItem>> list() {
        List<StaffTerritory> all = territoryRepository.findAll();
        // Nhân sự của mọi dòng: 1 câu (trước: 1 câu mỗi dòng).
        Map<Integer, User> staffById = new java.util.HashMap<>();
        userRepository.findAllById(all.stream().map(t -> Math.toIntExact(t.getUserId())).distinct().toList())
                .forEach(u -> staffById.put(u.getId(), u));
        List<TerritoryItem> items = all.stream().map(t -> {
            User staff = staffById.get(Math.toIntExact(t.getUserId()));
            return new TerritoryItem(
                    t.getUserId(),
                    staff != null ? staff.getFullName() : null,
                    staff != null ? staff.getEmail() : null,
                    t.getCountry(),
                    t.getRole(),
                    t.isManager());
        }).toList();
        return ResponseEntity.ok(items);
    }

    public record AddTerritoryRequest(@NotNull Long userId, @NotBlank String country, @NotBlank String role, Boolean isManager) {}

    @PostMapping
    public ResponseEntity<?> add(@jakarta.validation.Valid @RequestBody AddTerritoryRequest request) {
        String role = request.role().trim().toUpperCase();
        if (!ALLOWED_ROLES.contains(role)) {
            throw new BusinessException("TERRITORY_ROLE_INVALID", "Invalid role.");
        }
        String country = request.country().trim().toUpperCase();
        if (!ISO_COUNTRIES.contains(country)) {
            throw new BusinessException("TERRITORY_COUNTRY_INVALID", "Country must be an ISO 3166-1 alpha-2 code, e.g. VN.");
        }
        User staff = userRepository.findById(Math.toIntExact(request.userId())).orElse(null);
        UserRole requiredRole = UserRole.valueOf(role);
        if (staff == null || !staff.getRoles().contains(requiredRole)) {
            throw new BusinessException("TERRITORY_ROLE_MISSING", "This account does not have the role " + role + ".");
        }
        // Tài khoản đã khoá không nhận được lead: gán vùng cho họ chỉ làm routing chọn nhầm người.
        if (!staff.isEnabled()) {
            throw new BusinessException("TERRITORY_USER_LOCKED", "This account is locked.");
        }
        boolean manager = Boolean.TRUE.equals(request.isManager());
        if (manager) {
            territoryService.requireManagerRole(role);
        }
        if (territoryRepository.existsByUserIdAndCountryAndRole(request.userId(), country, role)) {
            // Thêm lại dòng đã có thì chỉ cập nhật cờ giám đốc khi client gửi rõ (null = giữ nguyên).
            if (request.isManager() != null) {
                territoryService.setManager(request.userId(), country, role, manager);
            }
            return ResponseEntity.ok(Map.of("success", true));
        }
        territoryRepository.save(StaffTerritory.builder()
                .userId(request.userId())
                .country(country)
                .role(role)
                .manager(manager)
                .createdAt(LocalDateTime.now())
                .build());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true));
    }

    public record SetManagerRequest(@NotNull Boolean manager) {}

    /** Đánh dấu hoặc bỏ đánh dấu "Giám đốc nước" cho một dòng vùng có sẵn. */
    @PatchMapping("/{userId}/{country}/{role}/manager")
    public ResponseEntity<?> setManager(@PathVariable Long userId, @PathVariable String country, @PathVariable String role,
                                        @jakarta.validation.Valid @RequestBody SetManagerRequest request) {
        territoryService.setManager(userId, country, role, request.manager());
        return ResponseEntity.ok(Map.of("success", true));
    }

    /** Xoá vùng (kèm dọn luật tỉnh của người đó ở nước ấy: xem {@code StaffTerritoryService.removeTerritory}). */
    @DeleteMapping("/{userId}/{country}/{role}")
    public ResponseEntity<?> remove(@PathVariable Long userId, @PathVariable String country, @PathVariable String role) {
        territoryService.removeTerritory(userId, country, role);
        return ResponseEntity.noContent().build();
    }
}
