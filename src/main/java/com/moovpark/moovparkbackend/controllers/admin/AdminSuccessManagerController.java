package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.SuccessManager;
import com.moovpark.moovparkbackend.repositories.SuccessManagerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/** CRUD Đối tác thành công (CSM) — mục 10 kế hoạch portal. Danh sách nhỏ, không cần phân trang. */
@RestController
@RequestMapping("/api/admin/success-managers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminSuccessManagerController {

    private final SuccessManagerRepository repository;

    @GetMapping
    public ResponseEntity<List<SuccessManager>> list() {
        return ResponseEntity.ok(repository.findAll());
    }

    public record UpsertRequest(String name, String email, String phone, String avatarUrl, Integer slaResponseHours) {}

    @PostMapping
    public ResponseEntity<SuccessManager> create(@RequestBody UpsertRequest request) {
        SuccessManager manager = SuccessManager.builder()
                .name(request.name())
                .email(request.email())
                .phone(request.phone())
                .avatarUrl(request.avatarUrl())
                .slaResponseHours(request.slaResponseHours() != null ? request.slaResponseHours() : 24)
                .createdAt(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(repository.save(manager));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SuccessManager> update(@PathVariable Long id, @RequestBody UpsertRequest request) {
        SuccessManager manager = repository.findById(id).orElse(null);
        if (manager == null) return ResponseEntity.notFound().build();
        if (request.name() != null) manager.setName(request.name());
        if (request.email() != null) manager.setEmail(request.email());
        if (request.phone() != null) manager.setPhone(request.phone());
        if (request.avatarUrl() != null) manager.setAvatarUrl(request.avatarUrl());
        if (request.slaResponseHours() != null) manager.setSlaResponseHours(request.slaResponseHours());
        return ResponseEntity.ok(repository.save(manager));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
