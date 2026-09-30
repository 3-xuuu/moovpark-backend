package com.moovpark.moovparkbackend.services;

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
    private final OperatingUnitService operatingUnitService;

    /**
     * Đảm bảo {@code callerPartnerId} được phép dùng {@code capability}.
     *
     * <ul>
     *   <li>ROOT (Center/Complex, parentId == null) → luôn cho phép (no-op).</li>
     *   <li>Chi nhánh con → chỉ cho phép nếu capability nằm trong
     *       {@code delegatedCapabilities} mà root đã bật.</li>
     * </ul>
     *
     * @throws ForbiddenException (403) nếu chi nhánh chưa được uỷ quyền — đây luôn là
     *         vấn đề PHÂN QUYỀN (thiếu capability), không phải request sai định dạng.
     *         ROLE-AUDIT (Đợt D, 22/09/2026): trước đây method này ném
     *         {@code BusinessException} (400) cho mọi capability trừ
     *         {@code MANAGE_REPORTS} (có bản {@code assertDelegatedOrForbidden} riêng
     *         từ P0-14). Gộp về 403 cho TẤT CẢ 45 call site sẵn có (StaffService,
     *         MoovPassKeyService, BankAccountService, JobPost/Interview/Application,
     *         Certificate(Template)Service, ReportTemplateService, StudentService,
     *         StudentImportService, PayrollService, TuitionPaymentProviderController,
     *         NotificationController...) — xoá {@code assertDelegatedOrForbidden}, chỉ
     *         còn 1 method duy nhất.
     */
    public void assertDelegated(Integer callerPartnerId, DelegatedCapability capability) {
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
        return isDelegated(caller, capability);
    }

    /**
     * Bản không ném lỗi, cho các luồng phải ĐỔI HÀNH VI theo uỷ quyền thay vì chặn —
     * ví dụ định tuyến tiền (L2): chi nhánh bị gỡ quyền thì tiền rơi về STK/cổng của root.
     */
    public boolean isDelegated(Partner partner, DelegatedCapability capability) {
        if (partner.getParentId() == null || partner.isCenter() || partner.isComplex()) {
            return true;
        }

        List<DelegatedCapability> caps = partner.getDelegatedCapabilities();
        if (caps == null || !caps.contains(capability)) {
            return false;
        }
        // P4.3 (§11.3 luật 2): khu tự vận hành không cầm tiền, không có lương riêng — kể cả khi
        //   dữ liệu cũ còn lưu công tắc. Chặn ở đây vì mọi luồng đều hỏi qua đây: định tuyến
        //   tiền (L2: STK + cổng), màn STK/cổng, đơn vị trả lương (P4.10). Hỏi node cha sau cùng
        //   để luồng thường không tốn truy vấn nào thêm.
        return !(DelegatedCapability.notForSelfOperatedZone().contains(capability)
                && operatingUnitService.isSelfOperatedZone(partner));
    }

    private String missingCapabilityMessage(DelegatedCapability capability) {
        return "This branch has not been granted the \"%s\" feature by its center. Please contact the center to enable it."
                .formatted(capability.label());
    }
}
