package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * DelegationGuard — chốt chặn nghiệp vụ cho branch delegation (Phase 2).
 *
 * <p>WHY tách component riêng (giống PartnerScopeResolver/PlanQuotaValidator):
 * nhiều service (staff giờ, moovpass/cert/report sau) đều cần CÙNG quy luật
 * "chi nhánh con chỉ được tự quản nếu ROOT đã uỷ quyền". Tập trung 1 chỗ tránh
 * divergence + 1 dòng gọi ở mỗi service.</p>
 *
 * <p>WHY enforce ở service layer (không phải SecurityConfig): route
 * {@code /api/partners/{id}/staff} rơi vào {@code anyRequest().authenticated()}
 * nên PARTNER role gọi được — authorization tinh (có quyền capability không) là
 * nghiệp vụ, KHÔNG tin client. FE ẩn menu chỉ là UX.</p>
 */
@Component
@RequiredArgsConstructor
public class DelegationGuard {

    private final PartnerRepository partnerRepository;

    /**
     * Đảm bảo {@code callerPartnerId} được phép dùng {@code capability}.
     *
     * <ul>
     *   <li>ROOT (Center/Complex, parentId == null) → luôn cho phép (no-op).</li>
     *   <li>Chi nhánh con → chỉ cho phép nếu capability nằm trong
     *       {@code delegatedCapabilities} mà root đã bật.</li>
     * </ul>
     *
     * @throws BusinessException (400 qua advice — giữ nguyên hành vi cũ cho MỌI
     *         capability khác đang dùng hàm này: MANAGE_STAFF, MANAGE_MOOVPASS,
     *         MANAGE_BANK_ACCOUNTS, MANAGE_RECRUITMENT, MANAGE_CERTIFICATES,
     *         MANAGE_STUDENTS...) nếu chi nhánh chưa được uỷ quyền. Chỉ
     *         {@code MANAGE_REPORTS} qua {@code ReportController} cần 403 riêng — dùng
     *         {@link #assertDelegatedOrForbidden} cho đúng chỗ đó, KHÔNG đổi hàm này
     *         (sẽ đổi status code của mọi capability khác, ngoài phạm vi được giao).
     */
    public void assertDelegated(Integer callerPartnerId, DelegatedCapability capability) {
        if (!isDelegated(callerPartnerId, capability)) {
            throw new BusinessException(missingCapabilityMessage(capability));
        }
    }

    /**
     * Giống {@link #assertDelegated} hệt về logic kiểm — chỉ khác mã lỗi: 403 (thiếu
     * quyền) thay vì 400 (yêu cầu sai). ROLE-AUDIT P0-14 (22/09/2026, đợt 2): thiếu
     * uỷ quyền MANAGE_REPORTS bản chất là vấn đề PHÂN QUYỀN, không phải request sai
     * định dạng — nhưng chỉ đổi cho {@code ReportController} theo đúng phạm vi được
     * giao; các capability khác (MANAGE_STAFF, MANAGE_MOOVPASS...) vẫn 400 qua
     * {@link #assertDelegated} như cũ. Ghi nhận: nhất quán hơn nếu MỌI capability
     * đều 403 (đây vốn luôn là vấn đề quyền, không phải business rule) — cân nhắc ở
     * lần dọn dẹp sau, không tự ý mở rộng ở đây.
     */
    public void assertDelegatedOrForbidden(Integer callerPartnerId, DelegatedCapability capability) {
        if (!isDelegated(callerPartnerId, capability)) {
            throw new ForbiddenException(missingCapabilityMessage(capability));
        }
    }

    /**
     * ROOT (Center/Complex, parentId == null) → luôn cho phép (true, no-op).
     * Chi nhánh con → chỉ cho phép nếu capability nằm trong {@code delegatedCapabilities}
     * mà root đã bật.
     */
    private boolean isDelegated(Integer callerPartnerId, DelegatedCapability capability) {
        Partner caller = partnerRepository.findById(callerPartnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + callerPartnerId));

        if (caller.getParentId() == null || caller.isCenter() || caller.isComplex()) {
            return true;
        }

        List<DelegatedCapability> caps = caller.getDelegatedCapabilities();
        return caps != null && caps.contains(capability);
    }

    private String missingCapabilityMessage(DelegatedCapability capability) {
        return "Chi nhánh chưa được trung tâm uỷ quyền tính năng \"%s\". Vui lòng liên hệ trung tâm để bật."
                .formatted(capability.label());
    }
}
