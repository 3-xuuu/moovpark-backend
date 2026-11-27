package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.VatInvoiceRequestResponses.VatInvoiceRequestItem;

import java.util.List;

/**
 * Gộp yêu cầu xuất VAT từ Guest Order + Event Registration + hoá đơn học phí cho kế toán xử lý.
 * Trước đây 2 nguồn này lưu invoice_requested/companyName/taxCode... nhưng
 * không ai đọc lại — RECEPTION chỉ thu thông tin lúc confirm/approve, kế toán
 * không có màn nào thấy để thực sự xuất hoá đơn.
 */
public interface VatInvoiceRequestService {

    /** partnerId của caller (root hoặc branch) — tự gộp cây bên trong. */
    List<VatInvoiceRequestItem> list(Integer partnerId);

    /**
     * Đánh dấu đã xuất hoá đơn thật (ngoài hệ thống) cho một yêu cầu.
     *
     * @param number số hoá đơn điện tử — BẮT BUỘC với nguồn INVOICE (học phí, cần lưu vết số HĐ); bỏ qua với nguồn khác
     * @param actorUserId người xử lý, ghi vào nhật ký vòng đời hoá đơn học phí
     */
    void markIssued(String sourceType, Integer sourceId, Integer partnerId, String number, Integer actorUserId);
}
