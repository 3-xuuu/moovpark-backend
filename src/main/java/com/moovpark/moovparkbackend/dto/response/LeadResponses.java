package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

public class LeadResponses {

    /** Card trong kanban + chi tiết. */
    @Builder
    public record LeadResponse(
            Integer id,
            /** Legacy alias của assignedPartnerId để client cũ tiếp tục lọc theo branch. */
            Integer partnerId,
            /** Legacy alias của assignedPartnerName. */
            String partnerName,
            /** Node nơi lead phát sinh; không đổi khi phân công. */
            Integer sourcePartnerId,
            String sourcePartnerName,
            /** Node đang chịu trách nhiệm xử lý và là boundary hiển thị dữ liệu. */
            Integer assignedPartnerId,
            String assignedPartnerName,
            /**
             * P4.3 (§11.3 luật 3): lead đang ở đơn vị do công ty khác vận hành. Người ở trụ sở chỉ
             * XEM (BE chặn ghi); chính đơn vị đó vẫn xử lý bình thường. Không phụ thuộc người xem —
             * FE ghép với việc người xem đứng ở root hay không.
             */
            boolean partnerRun,
            Integer assignedStaffId,
            String assignedStaffName,
            String parentName,
            String parentPhone,
            String parentEmail,
            String childName,
            String source,
            String stage,
            BigDecimal expectedValue,
            String note,
            /** Quan tâm gì — form public điền; null với lead nhập tay. */
            String interests,
            /** Ngày muốn ghé thăm, giữ nguyên chuỗi khách gõ. */
            String preferredVisitDate,
            Integer convertedStudentId,
            /** Hẹn liên hệ lại. Ở quá khứ = quá hạn; client so với đồng hồ máy. */
            String nextFollowUpAt,
            /** Lần chăm sóc gần nhất — thẻ im lâu thì cần nổi bật. */
            String lastActivityAt,
            String createdAt,
            String updatedAt
    ) {}

    /** Một dòng lịch sử chuyển stage. */
    @Builder
    public record StageEventResponse(
            Integer id,
            String fromStage,
            String toStage,
            Integer actorStaffId,
            String createdAt
    ) {}

    /** Một dòng nhật ký chăm sóc (gọi / Zalo / gặp / ghi chú). */
    @Builder
    public record ActivityResponse(
            Integer id,
            String type,
            String outcome,
            String content,
            Integer durationSeconds,
            Integer actorStaffId,
            String actorStaffName,
            /** Lúc việc THỰC SỰ xảy ra — dòng thời gian sắp theo mốc này. */
            String occurredAt,
            /** Lúc bản ghi được tạo. Lệch với occurredAt khi SALES ghi bù. */
            String createdAt
    ) {}

    /**
     * Trạng thái webhook intake — KHÔNG chứa bí mật.
     *
     * <p>Đọc được nhiều lần, nên tuyệt đối không đặt token vào đây. Muốn biết token
     * là gì thì phải xoay cái mới ({@link IntakeTokenSecret}).</p>
     */
    @Builder
    public record IntakeTokenStatus(
            /** Đã bật webhook chưa. */
            boolean enabled,
            /** Đường dẫn webhook, tương đối với base URL của API. */
            String webhookPath,
            /** Tên header mà bên gọi phải đặt chữ ký HMAC-SHA256 vào. */
            String signatureHeader
    ) {}

    /**
     * Token webhook vừa sinh. Trả về ĐÚNG MỘT LẦN, ngay sau khi xoay.
     *
     * <p>WHY không có endpoint đọc lại: token là bí mật ký HMAC. Một endpoint đọc
     * được nghĩa là bất kỳ tài khoản staff nào bị chiếm cũng lấy được nó và giả mạo
     * lead từ fanpage. Mất token thì xoay cái mới, không phải đi tra.</p>
     */
    @Builder
    public record IntakeTokenSecret(
            String token,
            String webhookPath,
            String signatureHeader
    ) {}

    /** Chi tiết lead: dòng thời gian stage + nhật ký chăm sóc. */
    @Builder
    public record LeadDetailResponse(
            LeadResponse lead,
            List<StageEventResponse> timeline,
            /** Mới nhất trước. */
            List<ActivityResponse> activities
    ) {}

    /**
     * Tải hiện tại của một SALES — số đo "đang ôm bao nhiêu việc còn sống", không phải
     * cohort tháng như bảng xếp hạng. Dùng cho màn phân bổ lead của chủ trường.
     */
    @Builder
    public record StaffWorkload(
            Integer staffId,
            String staffName,
            Integer partnerId,
            String partnerName,
            /** Lead còn sống (stage khác WON/LOST) đang gán cho người này. */
            int activeLeads,
            /** Lead NEW chưa chạm lần nào — phần dễ rơi nhất trong tải. */
            int newUnhandled,
            /** Lead có hẹn liên hệ lại đã quá giờ. */
            int overdueFollowUps,
            /** Tổng giá trị kỳ vọng của các lead còn sống — cân theo tiền, không chỉ theo đầu lead. */
            BigDecimal openValue
    ) {}

    /**
     * Bức tranh phân bổ toàn phễu: mỗi SALES một dòng (kể cả người 0 lead) + hồ nước
     * lead chưa ai nhận. Nguồn cho thanh tải + hành động dời lead sang người khác.
     */
    @Builder
    public record WorkloadResponse(
            List<StaffWorkload> rows,
            /** Lead còn sống chưa gán cho ai — pool để chia. */
            int unassigned
    ) {}
}
