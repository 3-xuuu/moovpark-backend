package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

public class SchoolContextResponses {

    /**
     * Ai đang đăng nhập, ở cấp nào — FE dùng để chọn shell (chủ trung tâm / chủ
     * chi nhánh / staff). KHÔNG suy từ chuỗi role: role "PARTNER" không phân biệt
     * được chi nhánh với trung tâm, còn chủ sở hữu thì không có StaffRole nào cả.
     */
    @Builder
    public record SchoolContext(
            /**
             * users.id của người đang đăng nhập. Chat lưu {@code messages.sender_id}
             * theo id NÀY, không phải staffId — client bắt buộc dùng nó làm senderId.
             */
            Integer userId,
            Integer partnerId,
            String partnerName,
            Integer rootId,
            String rootName,
            /** partnerId == rootId → caller ở trung tâm; false → ở chi nhánh. */
            boolean isRootNode,
            /** Tài khoản Partner (không có Staff row). */
            boolean isOwner,
            /** Null với chủ sở hữu. */
            Integer staffId,
            /** Null với chủ sở hữu; RECEPTION|ACADEMIC|SALES|ACCOUNTANT|GATE_SCANNER. */
            String role,
            /**
             * ISO 4217 của MỌI con số tiền trong tenant này (giá trị kỳ vọng của lead,
             * tải theo tiền của SALES, giá trị vòng đời phụ huynh, số tiền hoá đơn…).
             *
             * <p><b>WHY đặt ở ngữ cảnh chứ không nhét vào từng DTO?</b> Tiền tệ là thuộc
             * tính của TRUNG TÂM, không phải của từng lead hay từng hoá đơn — nó giống
             * nhau cho toàn bộ dữ liệu mà một người đăng nhập nhìn thấy. Nhét vào
             * {@code LeadResponse} nghĩa là lặp lại đúng ba ký tự đó trên mỗi lead của
             * mỗi lần tải kanban, và thêm một field phải nhớ set ở mọi builder mới.
             * Client đã gọi {@code /me/context} một lần rồi cache vĩnh viễn, nên đây là
             * chỗ rẻ nhất và khó quên nhất.</p>
             *
             * <p>Lấy theo country của partner GỐC — cùng nguồn với payroll, royalty,
             * revenue ledger và KPI, để một trung tâm không hiện hai loại tiền ở hai màn.</p>
             */
            String currencyCode
    ) {}

    /** Một chi nhánh con — dropdown lọc của chủ trung tâm. */
    @Builder
    public record BranchSummary(
            Integer id,
            String name
    ) {}
}
