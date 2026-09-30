package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * ZoneScopeResolver — resolve "effective partnerId" cho zone-scoped CRUD.
 *
 * MOI ENDPOINT zone-scoped (Class/Program/Course/Schedule) deu nhan optional
 * `?zoneId=` query param. Helper nay convert ve `partnerId` ma service hien tai
 * cua chung ta da hieu:
 *
 *   - PARTNER caller (zone admin): tra ve partner.id = zone cua ho. IGNORE explicit.
 *   - Root caller + explicit zoneId: validate cross-tenant + tra ve zoneId.
 *   - Root caller + null:
 *       * READ: tra ve rootTenantId. Service repo dung "OR c.partner.parentId = :p"
 *               -> tu nhien tra ve ALL classes/programs cua zone con (cross-zone).
 *       * WRITE: throw 400 — phai pick zone.
 *
 * WHY khong doi signature service (Scope record vv)?
 *   -> Repository da co JPQL chain (partner.parentId = :id). Tan dung — chi can
 *      controller convert va pass int. Tranh refactor 4 service + signature lan.
 */
@Service
@RequiredArgsConstructor
public class ZoneScopeResolver {

    private final PartnerService partnerService;
    private final PartnerRepository partnerRepository;
    private final OperatingUnitService operatingUnitService;

    /**
     * Read scope.
     * @return partnerId hieu qua de truyen vao service.findByPartnerId / pageByPartnerId.
     *         PARTNER -> zone.id; Root+zone -> zone.id; Root+null -> root.id (cross-zone).
     */
    public Integer resolveForRead(User user, Integer explicitZoneId) {
        return resolve(user, explicitZoneId, false);
    }

    /**
     * Write scope — bat buoc co zone target cho root caller.
     * @return zoneId chinh xac (non-null) cho INSERT/UPDATE/DELETE.
     */
    public Integer resolveForWrite(User user, Integer explicitZoneId) {
        return resolve(user, explicitZoneId, true);
    }

    private Integer resolve(User user, Integer explicitZoneId, boolean requireZone) {
        var caller = loadCallerPartner(user);

        // 1) PARTNER caller: own zone, ignore explicit.
        if (caller.getParentId() != null) {
            return caller.getId();
        }

        // 2) Root caller.
        Integer rootTenantId = caller.getId();

        if (explicitZoneId == null) {
            if (requireZone) {
                throw new BusinessException(
                        "Zone selection required. Please pick a zone first.");
            }
            return rootTenantId; // cross-zone read
        }

        // 3) Validate explicit zoneId thuoc root tenant nay.
        var targetZone = partnerRepository.findById(explicitZoneId)
                .orElseThrow(() -> new ResourceNotFoundException("Zone not found: " + explicitZoneId));
        if (targetZone.getParentId() == null || !targetZone.getParentId().equals(rootTenantId)) {
            throw new BusinessException(
                    "Zone %d khong thuoc tenant cua ban.".formatted(explicitZoneId));
        }
        // P4.3 (§11.3 luật 3): root chỉ xem lớp/bảng giá của đơn vị đối tác, không ghi.
        if (requireZone) {
            operatingUnitService.assertRootMayOperate(true, explicitZoneId);
        }
        return explicitZoneId;
    }

    private Partner loadCallerPartner(User user) {
        var summary = partnerService.findByUserId(user.getId());
        return partnerRepository.findById(summary.id())
                .orElseThrow(() -> new ResourceNotFoundException("Caller partner not found."));
    }
}
