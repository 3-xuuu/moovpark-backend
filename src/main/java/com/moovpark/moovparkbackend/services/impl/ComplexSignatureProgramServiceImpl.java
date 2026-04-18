package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.CreateSignatureProgramRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.ReorderRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.UpdateSignatureProgramRequest;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.AdminSignatureProgramResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ComplexSignatureProgram;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.ComplexSignatureProgramRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.ComplexSignatureProgramService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class ComplexSignatureProgramServiceImpl implements ComplexSignatureProgramService {

    private final ComplexSignatureProgramRepository repository;
    private final PartnerRepository partnerRepository;

    // ──────────────────── Query ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<AdminSignatureProgramResponse> listByAuthUser(Integer authUserId) {
        Integer partnerId = resolveComplexPartnerId(authUserId);
        return repository.findByPartnerIdOrderByDisplayOrderAsc(partnerId).stream()
                .map(this::toAdminDto)
                .toList();
    }

    // ──────────────────── Write ────────────────────

    @Override
    @Transactional
    public AdminSignatureProgramResponse create(Integer authUserId, CreateSignatureProgramRequest req) {
        Integer partnerId = resolveComplexPartnerId(authUserId);

        ComplexSignatureProgram entity = ComplexSignatureProgram.builder()
                .partnerId(partnerId)
                .name(req.name())
                .shortDesc(req.shortDesc())
                .icon(req.icon())
                .image(req.image())
                .themeColor(req.themeColor())
                .displayOrder(req.displayOrder() != null ? req.displayOrder() : 0)
                .isPublished(req.isPublished() != null ? req.isPublished() : Boolean.TRUE)
                .gallery(req.gallery() != null ? req.gallery() : List.of())
                .build();

        return toAdminDto(repository.save(entity));
    }

    @Override
    @Transactional
    public AdminSignatureProgramResponse update(Integer authUserId, Integer id, UpdateSignatureProgramRequest req) {
        ComplexSignatureProgram entity = loadAndAssertOwnership(authUserId, id);

        entity.setName(req.name());
        entity.setShortDesc(req.shortDesc());
        entity.setIcon(req.icon());
        entity.setImage(req.image());
        entity.setThemeColor(req.themeColor());
        if (req.displayOrder() != null) entity.setDisplayOrder(req.displayOrder());
        if (req.isPublished() != null) entity.setIsPublished(req.isPublished());
        if (req.gallery() != null) entity.setGallery(req.gallery());

        return toAdminDto(repository.save(entity));
    }

    @Override
    @Transactional
    public void delete(Integer authUserId, Integer id) {
        ComplexSignatureProgram entity = loadAndAssertOwnership(authUserId, id);
        repository.delete(entity);
    }

    @Override
    @Transactional
    public void reorder(Integer authUserId, ReorderRequest req) {
        Integer partnerId = resolveComplexPartnerId(authUserId);
        List<Integer> ids = req.orderedIds();
        if (ids == null || ids.isEmpty()) return;

        // Load all owned by Partner, build id → entity map for O(1) lookup.
        Map<Integer, ComplexSignatureProgram> ownedById = new HashMap<>();
        for (ComplexSignatureProgram p : repository.findByPartnerIdOrderByDisplayOrderAsc(partnerId)) {
            ownedById.put(p.getId(), p);
        }

        // WHY validate từng id thuộc Partner trước khi ghi?
        // -> Atomic: nếu có id lạ, reject toàn bộ, không ghi nửa chừng gây inconsistent order.
        for (Integer id : ids) {
            if (!ownedById.containsKey(id)) {
                throw new BusinessException("Signature program " + id + " không thuộc Complex của bạn");
            }
        }

        IntStream.range(0, ids.size()).forEach(i -> {
            ComplexSignatureProgram p = ownedById.get(ids.get(i));
            p.setDisplayOrder(i);
        });
        repository.saveAll(ownedById.values());
    }

    // ──────────────────── Security helpers ────────────────────

    /**
     * Resolve authenticated user → partnerId, đồng thời assert:
     *  - User có Partner gắn vào
     *  - Partner đó là type COMPLEX (không cho CENTER/PARTNER gọi nhầm)
     */
    private Integer resolveComplexPartnerId(Integer authUserId) {
        Partner partner = partnerRepository.findByUserId(authUserId)
                .orElseThrow(() -> new BusinessException("User chưa được gắn với Complex nào"));

        if (partner.getType() != PartnerType.COMPLEX) {
            throw new BusinessException("Chức năng này chỉ dành cho Complex");
        }
        return partner.getId();
    }

    /**
     * Load entity + kiểm tra nó thuộc về Partner của authUser.
     * WHY tách method riêng? -> update/delete cùng pattern, tránh duplicate check.
     */
    private ComplexSignatureProgram loadAndAssertOwnership(Integer authUserId, Integer id) {
        Integer partnerId = resolveComplexPartnerId(authUserId);
        ComplexSignatureProgram entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Signature program not found: " + id));

        if (!entity.getPartnerId().equals(partnerId)) {
            // Trả ResourceNotFound thay vì Forbidden để không leak existence cho attacker.
            throw new ResourceNotFoundException("Signature program not found: " + id);
        }
        return entity;
    }

    // ──────────────────── Mapper ────────────────────

    private AdminSignatureProgramResponse toAdminDto(ComplexSignatureProgram e) {
        return new AdminSignatureProgramResponse(
                e.getId(),
                e.getPartnerId(),
                e.getName(),
                e.getShortDesc(),
                e.getIcon(),
                e.getImage(),
                e.getThemeColor(),
                e.getDisplayOrder(),
                e.getIsPublished(),
                e.getGallery(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}
