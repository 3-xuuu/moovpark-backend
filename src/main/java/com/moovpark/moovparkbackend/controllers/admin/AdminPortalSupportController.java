package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.PortalSupportRequest;
import com.moovpark.moovparkbackend.repositories.PortalSupportRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/admin/system/support-requests")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminPortalSupportController {
    private final PortalSupportRequestRepository repository;

    @GetMapping
    public List<PortalSupportRequest> list() {
        return repository.findTop200ByOrderByCreatedAtDesc();
    }

    @PatchMapping("/{id}")
    public ResponseEntity<PortalSupportRequest> update(@PathVariable Integer id, @RequestBody UpdateStatus body) {
        PortalSupportRequest row = repository.findById(id).orElseThrow();
        row.setStatus(body.status());
        if ("RESOLVED".equals(body.status()) || "CLOSED".equals(body.status())) {
            row.setResolvedAt(LocalDateTime.now());
        }
        return ResponseEntity.ok(repository.save(row));
    }

    public record UpdateStatus(String status) {}
}
