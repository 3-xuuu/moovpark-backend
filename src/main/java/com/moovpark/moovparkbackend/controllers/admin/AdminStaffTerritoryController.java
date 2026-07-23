package com.moovpark.moovparkbackend.controllers.admin;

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
import java.util.Map;
import java.util.Set;

/**
 * Quản lý lãnh thổ nhân sự (sales + accountant) — mỗi người ↔ multi quốc gia — chỉ
 * SYSTEM_ADMIN. Xem PORTAL_FLOW_HARDENING_PLAN.md mục P1.
 */
@RestController
@RequestMapping("/api/admin/staff-territories")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminStaffTerritoryController {

    private static final Set<String> ALLOWED_ROLES = Set.of("SYSTEM_SALES", "SYSTEM_ACCOUNTANT");

    private final StaffTerritoryRepository territoryRepository;
    private final UserRepository userRepository;

    public record TerritoryItem(Long userId, String staffName, String staffEmail, String country, String role) {}

    @GetMapping
    public ResponseEntity<List<TerritoryItem>> list() {
        List<StaffTerritory> all = territoryRepository.findAll();
        List<TerritoryItem> items = all.stream().map(t -> {
            User staff = userRepository.findById(Math.toIntExact(t.getUserId())).orElse(null);
            return new TerritoryItem(
                    t.getUserId(),
                    staff != null ? staff.getFullName() : null,
                    staff != null ? staff.getEmail() : null,
                    t.getCountry(),
                    t.getRole());
        }).toList();
        return ResponseEntity.ok(items);
    }

    public record AddTerritoryRequest(@NotNull Long userId, @NotBlank String country, @NotBlank String role) {}

    @PostMapping
    public ResponseEntity<?> add(@jakarta.validation.Valid @RequestBody AddTerritoryRequest request) {
        String role = request.role().trim().toUpperCase();
        if (!ALLOWED_ROLES.contains(role)) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Vai trò không hợp lệ."));
        }
        User staff = userRepository.findById(Math.toIntExact(request.userId())).orElse(null);
        UserRole requiredRole = UserRole.valueOf(role);
        if (staff == null || !staff.getRoles().contains(requiredRole)) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Tài khoản này không có vai trò " + role + "."));
        }
        String country = request.country().trim().toUpperCase();
        if (territoryRepository.existsByUserIdAndCountryAndRole(request.userId(), country, role)) {
            return ResponseEntity.ok(Map.of("success", true));
        }
        territoryRepository.save(StaffTerritory.builder()
                .userId(request.userId())
                .country(country)
                .role(role)
                .createdAt(LocalDateTime.now())
                .build());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true));
    }

    @DeleteMapping("/{userId}/{country}/{role}")
    public ResponseEntity<?> remove(@PathVariable Long userId, @PathVariable String country, @PathVariable String role) {
        territoryRepository.deleteByUserIdAndCountryAndRole(userId, country.toUpperCase(), role.toUpperCase());
        return ResponseEntity.noContent().build();
    }
}
