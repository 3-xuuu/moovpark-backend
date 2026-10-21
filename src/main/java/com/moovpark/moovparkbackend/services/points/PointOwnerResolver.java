package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chủ ví của người đang dùng app (docs/WALLET_POINTS_PLAN.md §3.1): phụ huynh (cả nhà dùng chung) hoặc
 * giáo viên, ở đúng một tổ hợp. Dùng chung cho nạp (W2) và trả (W3).
 *
 * <p>WHY suy từ token, không nhận {@code parentId} / {@code teacherId}: mỗi người chỉ có một ví ở tổ hợp
 * của mình — không có gì để chọn, nên cũng không có gì để giả mạo.</p>
 */
@Component
@RequiredArgsConstructor
public class PointOwnerResolver {

    private final ParentRepository parentRepository;
    private final TeacherRepository teacherRepository;
    private final PartnerRepository partnerRepository;

    public record Owner(Integer rootId, PointWalletOwnerType type, Integer id, Integer userId, String name) {}

    /** Phụ huynh: tổ hợp của node phụ huynh. Giáo viên: {@code rootTenantId}. */
    @Transactional(readOnly = true)
    public Owner resolve(CallerContext ctx) {
        if (ctx.isParent()) {
            var parent = parentRepository.findById(ctx.parentId())
                    .orElseThrow(() -> new ForbiddenException("Only parents may access this resource."));
            Integer rootId = partnerRepository.findById(parent.getPartnerId())
                    .map(Partner::resolveTenantRootId).orElse(null);
            if (rootId == null) {
                throw new ForbiddenException("This parent account does not belong to any complex or center.");
            }
            return new Owner(rootId, PointWalletOwnerType.PARENT, parent.getId(), parent.getUserId(),
                    parent.getFullName());
        }
        if (ctx.isTeacher()) {
            var teacher = teacherRepository.findById(ctx.teacherId())
                    .orElseThrow(() -> new ForbiddenException("Only teachers may access this resource."));
            return new Owner(ctx.rootId(), PointWalletOwnerType.TEACHER, teacher.getId(), teacher.getUserId(),
                    teacher.getFullName());
        }
        throw new ForbiddenException("The points wallet is for parents and teachers.");
    }

    /**
     * Nạp trước hồ sơ chủ của nhiều ví trong 2 câu, để {@link #nameOf} gọi sau đó cho từng dòng trúng cache
     * cấp 1 thay vì 1 câu mỗi dòng (danh sách đơn tiêu điểm / lệnh nạp — docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.12).
     */
    @Transactional(readOnly = true)
    public void prefetchOwners(java.util.Collection<com.moovpark.moovparkbackend.models.PointWallet> wallets) {
        var parentIds = wallets.stream().filter(w -> w != null && w.getOwnerType() == PointWalletOwnerType.PARENT)
                .map(com.moovpark.moovparkbackend.models.PointWallet::getOwnerId).distinct().toList();
        var teacherIds = wallets.stream().filter(w -> w != null && w.getOwnerType() == PointWalletOwnerType.TEACHER)
                .map(com.moovpark.moovparkbackend.models.PointWallet::getOwnerId).distinct().toList();
        parentRepository.findAllById(parentIds);
        teacherRepository.findAllById(teacherIds);
    }

    /** Tên chủ ví để hiện ở quầy / hoá đơn / Collection Hub. */
    @Transactional(readOnly = true)
    public String nameOf(PointWalletOwnerType type, Integer ownerId) {
        return switch (type) {
            case PARENT -> parentRepository.findById(ownerId).map(p -> p.getFullName()).orElse(null);
            case TEACHER -> teacherRepository.findById(ownerId).map(t -> t.getFullName()).orElse(null);
        };
    }

    /** {@code users.id} của chủ ví — để gửi thông báo đích danh. */
    @Transactional(readOnly = true)
    public Integer userIdOf(PointWalletOwnerType type, Integer ownerId) {
        return switch (type) {
            case PARENT -> parentRepository.findById(ownerId).map(p -> p.getUserId()).orElse(null);
            case TEACHER -> teacherRepository.findById(ownerId).map(t -> t.getUserId()).orElse(null);
        };
    }
}
