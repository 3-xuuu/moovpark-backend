package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.ReceivablePage;
import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.TransactionPage;

import java.util.Collection;

/**
 * Hub "Thu tiền" (docs/COLLECTION_HUB_PLAN.md đợt C) — 2 màn đọc phía staff.
 * Scope ({@code partnerIds}) do controller resolve: caller + zone con, hoặc đúng 1 zone
 * khi header zone-selector chọn (mirror PartnerInvoiceController).
 */
public interface CollectionHubService {

    /**
     * Khoản phải thu (tuition_charges).
     *
     * @param status DRAFT | DUE | PAID | CANCELLED | OVERDUE (dẫn xuất: DUE và dueDate < hôm nay) | null = tất cả
     * @param q      khớp không phân biệt hoa thường: tên HV/PH, lớp, gói, chi nhánh, số tiền, mã HP{id}
     */
    ReceivablePage listReceivables(Collection<Integer> partnerIds, String status, String q, int page, int size);

    /**
     * Giao dịch = mọi lần cố gắng trả tiền (link online + ảnh chuyển khoản tay).
     *
     * @param status PENDING | SUCCEEDED | FAILED | EXPIRED | CANCELLED | REJECTED | null
     * @param kind   ONLINE | MANUAL | null
     */
    TransactionPage listTransactions(Collection<Integer> partnerIds, String kind, String status, String q,
                                     int page, int size);
}
