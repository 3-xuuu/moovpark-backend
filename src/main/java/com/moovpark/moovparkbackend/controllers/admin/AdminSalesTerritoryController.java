package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.SalesTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.SalesTerritoryRepository;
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

/**
 * Quản lý lãnh thổ sales — mỗi sales ↔ multi quốc gia — chỉ SYSTEM_ADMIN.
 * Xem PORTAL_SALES_TERRITORY_PLAN.md mục A5.
 */
@RestController
@RequestMapping("/api/admin/sales-territories")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminSalesTerritoryController {

    private final SalesTerritoryRepository territoryRepository;
    private final UserRepository userRepository;

    public record TerritoryItem(Long userId, String salesName, String salesEmail, String country) {}

    @GetMapping
    public ResponseEntity<List<TerritoryItem>> list() {
        List<SalesTerritory> all = territoryRepository.findAll();
        List<TerritoryItem> items = all.stream().map(t -> {
            User sales = userRepository.findById(Math.toIntExact(t.getUserId())).orElse(null);
            return new TerritoryItem(
                    t.getUserId(),
                    sales != null ? sales.getFullName() : null,
                    sales != null ? sales.getEmail() : null,
                    t.getCountry());
        }).toList();
        return ResponseEntity.ok(items);
    }

    public record AddTerritoryRequest(@NotNull Long userId, @NotBlank String country) {}

    @PostMapping
    public ResponseEntity<?> add(@jakarta.validation.Valid @RequestBody AddTerritoryRequest request) {
        User sales = userRepository.findById(Math.toIntExact(request.userId())).orElse(null);
        if (sales == null || !sales.getRoles().contains(UserRole.SYSTEM_SALES)) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Tài khoản này không phải sales hệ thống."));
        }
        String country = request.country().trim().toUpperCase();
        if (territoryRepository.existsByUserIdAndCountry(request.userId(), country)) {
            return ResponseEntity.ok(Map.of("success", true));
        }
        territoryRepository.save(SalesTerritory.builder()
                .userId(request.userId())
                .country(country)
                .createdAt(LocalDateTime.now())
                .build());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true));
    }

    @DeleteMapping("/{userId}/{country}")
    public ResponseEntity<?> remove(@PathVariable Long userId, @PathVariable String country) {
        territoryRepository.deleteByUserIdAndCountry(userId, country.toUpperCase());
        return ResponseEntity.noContent().build();
    }
}
