package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TenantDeletionRequest;
import com.moovpark.moovparkbackend.repositories.TenantDeletionRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** TC-F-13: tenant-owner deletion request with an SLA and an auditable queue. */
@Service
@RequiredArgsConstructor
public class TenantDeletionRequestService {

    private final TenantDeletionRequestRepository repository;

    @Value("${app.privacy.request-sla-days:30}")
    private int slaDays;

    @Transactional
    public TenantDeletionRequest submit(Integer rootTenantId, Integer userId, String reason) {
        repository.findFirstByRootTenantIdAndStatusOrderByRequestedAtDesc(rootTenantId, "PENDING")
                .ifPresent(existing -> { throw new BusinessException("TENANT_DELETION_ALREADY_PENDING",
                        "A tenant deletion request is already pending."); });
        TenantDeletionRequest request = new TenantDeletionRequest();
        request.setRootTenantId(rootTenantId);
        request.setRequestedByUserId(userId);
        request.setReason(reason == null ? null : reason.trim());
        request.setStatus("PENDING");
        request.setRequestedAt(LocalDateTime.now());
        request.setDueAt(LocalDateTime.now().plusDays(Math.max(1, slaDays)));
        return repository.save(request);
    }

    @Transactional(readOnly = true)
    public TenantDeletionRequest latest(Integer rootTenantId) {
        return repository.findByRootTenantIdOrderByRequestedAtDesc(rootTenantId).stream().findFirst().orElse(null);
    }

    @Transactional
    public TenantDeletionRequest cancel(Long id, Integer rootTenantId, Integer userId) {
        TenantDeletionRequest request = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant deletion request not found."));
        if (!request.getRootTenantId().equals(rootTenantId)) {
            throw new ForbiddenException("Request is outside your tenant.");
        }
        if (!"PENDING".equals(request.getStatus())) {
            throw new BusinessException("Request is already " + request.getStatus() + ".");
        }
        request.setStatus("CANCELLED");
        request.setResolvedAt(LocalDateTime.now());
        request.setResolvedByUserId(userId);
        request.setResolutionNote("Cancelled by tenant owner");
        return repository.save(request);
    }

    @Transactional(readOnly = true)
    public List<TenantDeletionRequest> pending() {
        return repository.findByStatusOrderByRequestedAtAsc("PENDING");
    }

    @Transactional
    public TenantDeletionRequest resolve(Long id, String status, Integer adminUserId, String note) {
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) {
            throw new BusinessException("Use APPROVED or REJECTED.");
        }
        TenantDeletionRequest request = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant deletion request not found."));
        if (!"PENDING".equals(request.getStatus())) {
            throw new BusinessException("Request is already " + request.getStatus() + ".");
        }
        request.setStatus(status);
        request.setResolvedAt(LocalDateTime.now());
        request.setResolvedByUserId(adminUserId);
        request.setResolutionNote(note);
        return repository.save(request);
    }
}
