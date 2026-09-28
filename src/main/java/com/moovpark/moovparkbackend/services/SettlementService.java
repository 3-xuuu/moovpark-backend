package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.SettlementResponses.RoyaltyReport;
import com.moovpark.moovparkbackend.dto.response.SettlementResponses.SettlementReport;
import com.moovpark.moovparkbackend.models.User;

/**
 * P3 (docs/ROLE_FUNCTION_MAP.md §10) — đối soát công nợ nội bộ giữa root và chi nhánh.
 *
 * <p>Công thức một kỳ: <b>số dư ròng = (tiền root đang giữ hộ chi nhánh) − (hoa hồng chi
 * nhánh nợ root)</b>. Mỗi kỳ chỉ chuyển tiền MỘT lần, theo MỘT chiều.</p>
 *
 * <p>Kỳ luôn là một THÁNG (`YYYY-MM`) để khớp kỳ royalty MoovPark ↔ root đang có —
 * một chi nhánh và root không bao giờ đối soát trên hai mốc thời gian khác nhau.</p>
 *
 * <p><b>Phạm vi lấy từ {@link CallerContextService}, không nhận từ client:</b> root (chủ
 * hoặc kế toán gắn root) thấy mọi chi nhánh; chi nhánh chỉ thấy dòng của chính nó.</p>
 */
public interface SettlementService {

    /**
     * Bảng đối soát root ↔ chi nhánh của kỳ {@code period} cho caller.
     *
     * @param period định dạng "YYYY-MM"
     */
    SettlementReport getBranchSettlement(User caller, String period);

    /**
     * Bản chỉ-xem kỳ royalty MoovPark ↔ root (tab "Với MoovPark"). Chỉ root chịu phí nền
     * tảng (COMPLEX / CENTER Hyper) mới có số; còn lại trả {@code applicable = false}.
     */
    RoyaltyReport getRoyaltySettlement(User caller, String period);

    /**
     * Chốt kỳ của một chi nhánh: đóng băng số hiện tại để hai bên chuyển tiền theo đúng con
     * số đó, không theo con số "tính lại hôm nay".
     *
     * <p>Chỉ người đứng ở NODE ROOT (chủ root hoặc kế toán gắn root) — chi nhánh chỉ xem
     * (§4). Đã chốt rồi thì không chốt lại.</p>
     *
     * @param period định dạng "YYYY-MM"
     */
    SettlementReport closePeriod(User caller, Integer branchId, String period);

    /**
     * Đánh dấu đã chuyển tiền cho một kỳ ĐÃ CHỐT (CLOSED → SETTLED), kèm chứng từ nếu có.
     * Cùng vai trò với {@link #closePeriod}.
     */
    SettlementReport markSettled(User caller, Long periodId, String proofUrl);
}
