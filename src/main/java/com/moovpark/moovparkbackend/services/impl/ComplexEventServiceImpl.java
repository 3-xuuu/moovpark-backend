package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.CreateEventRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.ReorderRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.UpdateEventRequest;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.AdminComplexEventResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ComplexEvent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.ComplexEventRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.ComplexEventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class ComplexEventServiceImpl implements ComplexEventService {

    private final ComplexEventRepository repository;
    private final PartnerRepository partnerRepository;

    // ──────────────────── Query ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<AdminComplexEventResponse> listByAuthUser(Integer authUserId) {
        Integer partnerId = resolveComplexPartnerId(authUserId);
        return repository.findByPartnerIdOrderByDisplayOrderAsc(partnerId).stream()
                .map(this::toAdminDto)
                .toList();
    }

    // ──────────────────── Write ────────────────────

    @Override
    @Transactional
    public AdminComplexEventResponse create(Integer authUserId, CreateEventRequest req) {
        Integer partnerId = resolveComplexPartnerId(authUserId);
        validateDateRange(req.startDate(), req.endDate());

        ComplexEvent entity = ComplexEvent.builder()
                .partnerId(partnerId)
                .title(req.title())
                .tag(req.tag())
                .description(req.description())
                .coverImage(req.coverImage())
                .gallery(req.gallery() != null ? req.gallery() : List.of())
                .startDate(req.startDate())
                .endDate(req.endDate())
                .location(req.location())
                .ctaText(req.ctaText())
                .ctaPhone(req.ctaPhone())
                .isPublished(req.isPublished() != null ? req.isPublished() : Boolean.TRUE)
                .displayOrder(req.displayOrder() != null ? req.displayOrder() : 0)
                .build();

        return toAdminDto(repository.save(entity));
    }

    @Override
    @Transactional
    public AdminComplexEventResponse update(Integer authUserId, Integer id, UpdateEventRequest req) {
        ComplexEvent entity = loadAndAssertOwnership(authUserId, id);
        validateDateRange(req.startDate(), req.endDate());

        entity.setTitle(req.title());
        entity.setTag(req.tag());
        entity.setDescription(req.description());
        entity.setCoverImage(req.coverImage());
        if (req.gallery() != null) entity.setGallery(req.gallery());
        entity.setStartDate(req.startDate());
        entity.setEndDate(req.endDate());
        entity.setLocation(req.location());
        entity.setCtaText(req.ctaText());
        entity.setCtaPhone(req.ctaPhone());
        if (req.isPublished() != null) entity.setIsPublished(req.isPublished());
        if (req.displayOrder() != null) entity.setDisplayOrder(req.displayOrder());

        return toAdminDto(repository.save(entity));
    }

    @Override
    @Transactional
    public void delete(Integer authUserId, Integer id) {
        ComplexEvent entity = loadAndAssertOwnership(authUserId, id);
        repository.delete(entity);
    }

    @Override
    @Transactional
    public void reorder(Integer authUserId, ReorderRequest req) {
        Integer partnerId = resolveComplexPartnerId(authUserId);
        List<Integer> ids = req.orderedIds();
        if (ids == null || ids.isEmpty()) return;

        Map<Integer, ComplexEvent> ownedById = new HashMap<>();
        for (ComplexEvent e : repository.findByPartnerIdOrderByDisplayOrderAsc(partnerId)) {
            ownedById.put(e.getId(), e);
        }

        for (Integer id : ids) {
            if (!ownedById.containsKey(id)) {
                throw new BusinessException("Event " + id + " không thuộc Complex của bạn");
            }
        }

        IntStream.range(0, ids.size()).forEach(i -> {
            ComplexEvent e = ownedById.get(ids.get(i));
            e.setDisplayOrder(i);
        });
        repository.saveAll(ownedById.values());
    }

    // ──────────────────── Helpers ────────────────────

    /**
     * WHY validate ở service thay vì @AssertTrue trên DTO?
     * -> Cần null-safe: cả 2 null hợp lệ (always-on), cả 2 có giá trị → end > start.
     *    Logic này dễ biểu đạt bằng Java thuần hơn annotation.
     */
    private void validateDateRange(LocalDateTime start, LocalDateTime end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new BusinessException("endDate phải sau startDate");
        }
    }

    private Integer resolveComplexPartnerId(Integer authUserId) {
        Partner partner = partnerRepository.findByUserId(authUserId)
                .orElseThrow(() -> new BusinessException("User chưa được gắn với Complex nào"));

        if (partner.getType() != PartnerType.COMPLEX) {
            throw new BusinessException("Chức năng này chỉ dành cho Complex");
        }
        return partner.getId();
    }

    private ComplexEvent loadAndAssertOwnership(Integer authUserId, Integer id) {
        Integer partnerId = resolveComplexPartnerId(authUserId);
        ComplexEvent entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found: " + id));

        if (!entity.getPartnerId().equals(partnerId)) {
            throw new ResourceNotFoundException("Event not found: " + id);
        }
        return entity;
    }

    private AdminComplexEventResponse toAdminDto(ComplexEvent e) {
        return new AdminComplexEventResponse(
                e.getId(),
                e.getPartnerId(),
                e.getTitle(),
                e.getTag(),
                e.getDescription(),
                e.getCoverImage(),
                e.getGallery(),
                e.getStartDate(),
                e.getEndDate(),
                e.getLocation(),
                e.getCtaText(),
                e.getCtaPhone(),
                e.getIsPublished(),
                e.getDisplayOrder(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}
