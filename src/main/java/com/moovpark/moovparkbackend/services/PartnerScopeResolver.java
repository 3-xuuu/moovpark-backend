package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * PartnerScopeResolver — Resolve "tap hop partner ids" thuoc pham vi cua 1 admin.
 *
 * WHY tach component rieng?
 *   → Nhieu nghiep vu (events, event-registrations, courses, teachers, ...) deu can
 *     cung quy luat: neu admin la COMPLEX/CENTER thi gom them children (zones/branches).
 *     Tap trung 1 cho de tranh divergence — sau nay them rule "exclude SUSPENDED"
 *     hoac "filter theo plan" thi sua mot lan.
 *
 * Rule:
 *   - COMPLEX hoac CENTER  → [self, ...childrenIds]
 *   - PARTNER / MOOVPASS   → [self]  (zone/branch chi thay duoc data cua chinh no)
 *   - Partner khong ton tai → [self] (defensive — caller xu ly ResourceNotFound o tang ngoai)
 */
@Component
@RequiredArgsConstructor
public class PartnerScopeResolver {

    private final PartnerRepository partnerRepository;

    /**
     * Tra ve danh sach partnerIds ma admin cua {@code partnerId} co quyen xem.
     * Khong throw — caller tu validate partner ton tai khi can.
     */
    public List<Integer> resolve(Integer partnerId) {
        if (partnerId == null) return List.of();

        Partner p = partnerRepository.findById(partnerId).orElse(null);
        if (p == null) return List.of(partnerId);

        if (p.isComplex() || p.isCenter()) {
            List<Integer> ids = new ArrayList<>();
            ids.add(partnerId);
            ids.addAll(partnerRepository.findIdsByParentId(partnerId));
            return ids;
        }
        return List.of(partnerId);
    }
}
