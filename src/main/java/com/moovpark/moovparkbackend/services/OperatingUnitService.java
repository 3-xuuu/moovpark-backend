package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Đơn vị vận hành (ĐVVH) — docs/ROLE_FUNCTION_MAP.md §11.3 luật 5 (P4.3).
 *
 * <p>MỘT chỗ trả lời "việc này thuộc đơn vị nào": đơn vị nào có kỳ đối soát, ai vào bảng lương
 * của ai, và về sau học viên thuộc đâu, chat "Nhà trường" về đâu, dòng nào trong Ma trận.</p>
 *
 * <pre>
 *   Chi nhánh CENTER (trực thuộc hay nhượng quyền) → chính chi nhánh
 *   Tổ hợp COMPLEX                                  → tổ hợp
 *   Khu tự vận hành                                 → tổ hợp (khu chỉ là nhãn để thống kê)
 *   Khu cho thuê                                    → chính khu
 *   Trụ sở CENTER                                   → không có (trụ sở không bán gì)
 * </pre>
 *
 * <p>WHY không suy từ {@code operatedBy} một mình: khu tự vận hành và chi nhánh trực thuộc cùng
 * là {@code ROOT}, nhưng chi nhánh là một địa điểm thật (có tiền, người) còn khu chỉ là khu vực
 * trong tổ hợp. Phải biết node cha là CENTER hay COMPLEX.</p>
 */
@Service
@RequiredArgsConstructor
public class OperatingUnitService {

    private final PartnerRepository partnerRepository;

    /** Id của ĐVVH chứa {@code node}; {@code null} khi node là trụ sở CENTER. */
    @Transactional(readOnly = true)
    public Integer operatingUnitOf(Partner node) {
        if (node.getParentId() == null) {
            return node.isComplex() ? node.getId() : null;
        }
        return isSelfOperatedZone(node) ? node.getParentId() : node.getId();
    }

    /**
     * Node là khu tự vận hành của một tổ hợp (§11.2): chỉ là khu vực, không cầm tiền, không có
     * nhân sự hay lương riêng (§11.3 luật 2).
     */
    @Transactional(readOnly = true)
    public boolean isSelfOperatedZone(Partner node) {
        if (node.getParentId() == null || node.getOperatedBy() == OperatedBy.THIRD_PARTY) {
            return false;
        }
        return partnerRepository.findById(node.getParentId()).map(Partner::isComplex).orElse(false);
    }

    /**
     * P4.3 (§11.3 luật 3): lớp, lịch, chương trình/khoá học, bảng giá và học viên của đơn vị do
     * công ty khác vận hành là của họ — trụ sở chỉ XEM. Gọi ở mọi đường GHI dữ liệu vận hành mà
     * người ở root chọn node đích (bộ chọn chi nhánh ở header).
     *
     * <p>WHY không chặn đăng ký/thu tiền: khu cho thuê mặc định THU CHUNG qua quầy tổ hợp (§11.3
     * luật 3) — lễ tân tổ hợp xác nhận tiền cho khách thuê là việc đúng.</p>
     *
     * @param callerAtRoot người gọi đứng ở root (chủ root hoặc nhân viên gắn root)
     * @throws ForbiddenException node đích là đơn vị đối tác
     */
    @Transactional(readOnly = true)
    public void assertRootMayOperate(boolean callerAtRoot, Integer targetNodeId) {
        if (!callerAtRoot || targetNodeId == null) {
            return;
        }
        partnerRepository.findById(targetNodeId)
                .filter(node -> node.getParentId() != null && node.getOperatedBy() == OperatedBy.THIRD_PARTY)
                .ifPresent(node -> {
                    throw new ForbiddenException("\"" + node.getName() + "\" is run by a partner company — "
                            + "the headquarters can view its classes, students and leads but not change them.");
                });
    }

    /**
     * Bản không truy vấn, cho chỗ đã có sẵn node cha (vòng lặp qua chi nhánh của một root).
     *
     * @param root node cha của {@code node}
     */
    public static boolean isSelfOperatedZone(Partner node, Partner root) {
        return node.getParentId() != null
                && node.getOperatedBy() != OperatedBy.THIRD_PARTY
                && root != null && root.isComplex();
    }
}
