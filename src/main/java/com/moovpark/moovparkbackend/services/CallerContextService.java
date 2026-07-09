package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolve {@link CallerContext} một lần, dùng chung cho Lead + KPI.
 *
 * <p>WHY tách service: trước đây mỗi service tự viết {@code resolveCaller} và cả hai
 * đều coi "không có Staff row" = chủ trung tâm. Điều đó gộp nhầm chủ chi nhánh
 * (PARTNER, có {@code parentId}) vào chung nhóm với chủ trung tâm, nên không thể
 * gate riêng hai vai. Nhận diện root/branch phải nằm một chỗ.</p>
 */
@Service
@RequiredArgsConstructor
public class CallerContextService {

    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final PartnerService partnerService;

    @Transactional(readOnly = true)
    public CallerContext resolve(User user) {
        Staff staff = staffRepository.findByUserId(user.getId()).orElse(null);

        // Staff → node của staff. Không có Staff row → tài khoản Partner (chủ sở hữu).
        Integer partnerId = staff != null
                ? staff.getPartnerId()
                : partnerService.findByUserId(user.getId()).id();

        Partner node = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));

        boolean isRootNode = node.getParentId() == null;
        Integer rootId = isRootNode ? node.getId() : node.getParentId();
        String rootName = isRootNode
                ? node.getName()
                : partnerRepository.findById(rootId).map(Partner::getName).orElse(null);

        return new CallerContext(
                partnerId,
                rootId,
                isRootNode,
                staff != null ? staff.getId() : null,
                staff != null ? staff.getRole() : null,
                staff == null,
                node.getName(),
                rootName);
    }

    /**
     * {@code targetPartnerId} là chính node của caller hoặc một chi nhánh con trực tiếp.
     * Dùng khi caller chỉ định node sở hữu lead (root tạo lead hộ chi nhánh).
     */
    @Transactional(readOnly = true)
    public boolean ownsNode(CallerContext ctx, Integer targetPartnerId) {
        if (targetPartnerId == null || targetPartnerId.equals(ctx.partnerId())) return true;
        return partnerRepository.findById(targetPartnerId)
                .map(Partner::getParentId)
                .map(ctx.partnerId()::equals)
                .orElse(false);
    }

    /**
     * Staff {@code staffId} có nằm trong phạm vi (node của caller + các chi nhánh con) không.
     *
     * <p>WHY: {@code assign()} trước đây set thẳng staffId từ request. Gán lead cho staff
     * của tenant khác khiến lead "mồ côi" — không SALES nào query ra (query lọc cả
     * partnerId lẫn staffId), KPI không đếm, chỉ chủ sở hữu còn thấy.</p>
     */
    @Transactional(readOnly = true)
    public boolean staffInScope(CallerContext ctx, Integer staffId) {
        if (staffId == null) return true; // gỡ gán
        return staffRepository.findByIdAndRootScopeWithUser(staffId, ctx.partnerId()).isPresent();
    }
}
