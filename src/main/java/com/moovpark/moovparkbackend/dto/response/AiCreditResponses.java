package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Số dư credit Moov AI của 1 root — ghép ENTITLEMENT (backend) với CONSUMPTION
 * (ai-service).
 *
 * WHY phải ghép ở đây chứ không để ai-service tự trả `remaining`?
 * -> Hạn mức được cấp nằm ở backend (plan_limits + ai_addon_subscriptions);
 *    ai-service không sở hữu dữ liệu đó. Nếu nó tự tính remaining thì có HAI nguồn
 *    sự thật cho cùng một con số, và chúng sẽ lệch nhau mà không ai biết lệch từ
 *    lúc nào — cho tới khi khách so số trên màn hình với hoá đơn.
 */
public final class AiCreditResponses {

    private AiCreditResponses() {}

    /**
     * @param granted   Cấp cho tháng này. -1 = không giới hạn · 0 = AI tắt.
     * @param used       Đã tiêu + đang GIỮ cho lượt chạy dở.
     * @param remaining  {@code granted - used}, sàn 0. Null khi unlimited.
     * @param percentUsed Null khi unlimited — FE dùng để bật cảnh báo 80%/100%.
     * @param stale      true = không lấy được số tiêu thụ từ ai-service. FE PHẢI
     *                   hiện rõ thay vì vẽ thanh 0% trông như còn nguyên hạn mức.
     */
    public record CreditBalance(
            Integer rootId,
            String monthStart,
            int granted,
            int spent,
            int held,
            int used,
            Integer remaining,
            Integer percentUsed,
            boolean unlimited,
            boolean aiEnabled,
            int kbChunksUsed,
            List<PurposeSlice> byPurpose,
            List<PartnerSlice> byPartner,
            boolean stale,
            int topUpRemaining,
            Integer totalRemaining
    ) {}

    /** Credit theo loại hành động — trả lời "cái gì đang ăn hết credit". */
    public record PurposeSlice(String purpose, int credits, double costUsd) {}

    /** Credit theo chi nhánh — câu hỏi đầu tiên của mọi chuỗi nhiều cơ sở. */
    public record PartnerSlice(Integer partnerId, int credits) {}
}
