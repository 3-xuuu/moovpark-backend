package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.dto.request.PointRequests.SavePackageRequest;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PackageView;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointTopupPackage;
import com.moovpark.moovparkbackend.repositories.PointProgramRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupPackageRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Gói nạp điểm (docs/WALLET_POINTS_PLAN.md §3.1, W1). Chỉ chủ tổ hợp sửa; ai trong cây tổ hợp cũng
 * đọc được (lễ tân cần gói để nạp tại quầy ở W2).
 *
 * <p>Giá gói không lưu mà tính lúc đọc: {@code paidPoints × mệnh giá} (luật 6).</p>
 */
@Service
@RequiredArgsConstructor
public class PointPackageService {

    private final PointTopupPackageRepository packageRepository;
    private final PointProgramRepository programRepository;
    private final PointProgramService programService;
    private final PointsAccessGuard accessGuard;
    private final PointNameTranslations translations;

    @Transactional(readOnly = true)
    public List<PackageView> list(CallerContext ctx, boolean includeInactive) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        PointProgram program = programRepository.findByRootPartnerId(root.getId()).orElse(null);
        List<PointTopupPackage> packages = includeInactive
                ? packageRepository.findByRootPartnerIdOrderBySortOrderAscIdAsc(root.getId())
                : packageRepository.findByRootPartnerIdAndActiveTrueOrderBySortOrderAscIdAsc(root.getId());
        return packages.stream().map(p -> toView(p, program)).toList();
    }

    @Transactional
    public PackageView create(CallerContext ctx, SavePackageRequest req) {
        Partner root = requireWritableRoot(ctx);
        PointProgram program = programService.requireProgram(root.getId());
        PointTopupPackage saved = packageRepository.save(PointTopupPackage.builder()
                .rootPartnerId(root.getId())
                .name(req.name().trim())
                .paidPoints(req.paidPoints())
                .bonusPoints(req.bonusPoints())
                .active(true)
                .sortOrder(req.sortOrder() != null ? req.sortOrder() : 0)
                .build());
        translations.saved(PointNameTranslations.PACKAGE, saved.getId(), "name", saved.getName(), root.getId());
        return toView(saved, program);
    }

    @Transactional
    public PackageView update(CallerContext ctx, Integer packageId, SavePackageRequest req) {
        Partner root = requireWritableRoot(ctx);
        PointProgram program = programService.requireProgram(root.getId());
        PointTopupPackage pkg = findOwned(packageId, root.getId());
        pkg.setName(req.name().trim());
        pkg.setPaidPoints(req.paidPoints());
        pkg.setBonusPoints(req.bonusPoints());
        if (req.sortOrder() != null) pkg.setSortOrder(req.sortOrder());
        PointTopupPackage saved = packageRepository.save(pkg);
        translations.saved(PointNameTranslations.PACKAGE, saved.getId(), "name", saved.getName(), root.getId());
        return toView(saved, program);
    }

    @Transactional
    public PackageView setActive(CallerContext ctx, Integer packageId, boolean active) {
        Partner root = requireWritableRoot(ctx);
        PointTopupPackage pkg = findOwned(packageId, root.getId());
        pkg.setActive(active);
        return toView(packageRepository.save(pkg), programRepository.findByRootPartnerId(root.getId()).orElse(null));
    }

    private Partner requireWritableRoot(CallerContext ctx) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.requireRootOwner(ctx);
        accessGuard.assertPlanAllows(root.getId());
        return root;
    }

    /** Gói của tổ hợp khác coi như không tồn tại — không lộ id chéo tenant. */
    private PointTopupPackage findOwned(Integer packageId, Integer rootId) {
        return packageRepository.findById(packageId)
                .filter(p -> p.getRootPartnerId().equals(rootId))
                .orElseThrow(() -> new ResourceNotFoundException("Top-up package not found: #" + packageId));
    }

    private static PackageView toView(PointTopupPackage p, PointProgram program) {
        BigDecimal price = program != null
                ? program.getFaceValue().multiply(BigDecimal.valueOf(p.getPaidPoints()))
                : null;
        return new PackageView(p.getId(), p.getName(), price,
                program != null ? program.getCurrencyCode() : null,
                p.getPaidPoints(), p.getBonusPoints(), p.isActive(), p.getSortOrder(), 0, null);
    }
}
