package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Loại MoovPass nào bán được ở cây nào — docs/ROLE_FUNCTION_MAP.md §11.8 (chốt 2026-09-29).
 *
 * <ul>
 *   <li>Thẻ buổi học ({@link #SESSION}): mọi gói có MoovPass (Pro, CENTER Hyper, COMPLEX).</li>
 *   <li>Vé vào cổng ({@link #ENTRY}) / vé ngày ({@link #DAY}): CHỈ cây COMPLEX — chỉ tổ hợp là
 *       địa điểm có cổng; chi nhánh trung tâm chỉ có cửa lớp học.</li>
 * </ul>
 *
 * <p>WHY một component: luật này phải chặn ở cả 4 cửa — cấu hình giá (MoovPark admin),
 * phát hành thẻ, danh sách vé trên website và tạo đơn vé website. Viết rải từng nơi là
 * cách luật "website của CENTER" từng lệch nhau (L13).</p>
 */
@Component
@RequiredArgsConstructor
public class PassTypePolicy {

    /** {@code CenterKeyConfig.passType} / loại vé kỹ thuật lúc phát hành. */
    public static final int ENTRY = 1;
    public static final int DAY = 2;
    public static final int SESSION = 3;

    private final PartnerRepository partnerRepository;

    /** {@code node} là root hoặc chi nhánh/khu bất kỳ trong cây. */
    public boolean allows(Partner node, int passType) {
        if (passType != ENTRY && passType != DAY) return true;
        return isComplexTree(node);
    }

    public void assertAllowed(Partner node, int passType) {
        if (!allows(node, passType)) {
            throw new BusinessException(
                    "Entry and day passes are only available at complexes. Centers use MoovPass session passes.");
        }
    }

    /**
     * Có rao / bán vé này trên WEBSITE không (danh sách vé + đơn vé website). Chốt 2026-10-01:
     * website trung tâm không bán vé nào — thẻ buổi học của trung tâm chỉ cấp kèm học phí và nạp
     * thêm trên app, phụ huynh mua khoá học qua tư vấn. Chỉ tổ hợp rao vé trên web.
     */
    public boolean sellsOnWebsite(Partner node, int passType) {
        return isComplexTree(node) && allows(node, passType);
    }

    public void assertSellsOnWebsite(Partner node, int passType) {
        if (!sellsOnWebsite(node, passType)) {
            throw new BusinessException(
                    "This school does not sell passes on its website. Please contact the school for a trial class.");
        }
    }

    private boolean isComplexTree(Partner node) {
        if (node.isComplex()) return true;
        if (node.getParentId() == null) return false;
        return partnerRepository.findById(node.getParentId()).map(Partner::isComplex).orElse(false);
    }
}
