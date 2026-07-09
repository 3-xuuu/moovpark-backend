package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

/**
 * Hồ sơ 360° của phụ huynh đứng sau một lead.
 *
 * <p>WHY: lúc SALES bấm gọi, thứ họ cần không phải là cái lead. Là "chị này con
 * đang học lớp Toán 3, hoá đơn tháng trước đã thanh toán, ba tháng trước từng hỏi
 * lớp tiếng Anh rồi bỏ". Không có màn này thì mỗi cuộc gọi bắt đầu từ con số 0.</p>
 */
public class ParentProfileResponses {

    /** Một học viên của phụ huynh, kèm lớp đang theo. */
    @Builder
    public record StudentSummary(
            Integer id,
            String fullName,
            String status,
            /** Lớp chưa rút. Rỗng = có hồ sơ nhưng chưa ghi danh lớp nào. */
            List<String> classNames
    ) {}

    /** Một hoá đơn học phí. */
    @Builder
    public record InvoiceSummary(
            Integer id,
            BigDecimal amount,
            /** PENDING / UPLOADED / CONFIRMED / REJECTED. */
            String status,
            String createdAt,
            String confirmedAt
    ) {}

    /** Lần hỏi trước của cùng phụ huynh này. */
    @Builder
    public record RelatedLead(
            Integer id,
            String stage,
            String source,
            String childName,
            BigDecimal expectedValue,
            String createdAt
    ) {}

    /**
     * @param linked        có tìm ra hồ sơ {@code Parent} không. False = phụ huynh mới
     *                      hoàn toàn; mọi list bên dưới rỗng trừ {@code relatedLeads}.
     * @param parentUserId  {@code users.id} — chat lưu {@code messages.sender_id} theo
     *                      id NÀY, nên đây là thứ FE cần để mở hội thoại. Null khi phụ
     *                      huynh có hồ sơ nhưng chưa có tài khoản đăng nhập.
     */
    @Builder
    public record ParentProfileResponse(
            boolean linked,
            Integer parentId,
            Integer parentUserId,
            String fullName,
            String phone,
            String email,
            List<StudentSummary> students,
            List<InvoiceSummary> invoices,
            /** Lead khác của cùng phụ huynh, mới nhất trước. Không gồm lead đang mở. */
            List<RelatedLead> relatedLeads,
            /** Tổng tiền đã xác nhận thu — con số duy nhất trả lời "khách này giá trị bao nhiêu". */
            BigDecimal lifetimeValue
    ) {}
}
