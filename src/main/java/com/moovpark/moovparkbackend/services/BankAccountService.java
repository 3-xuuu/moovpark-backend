package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.SaveBankAccountRequest;
import com.moovpark.moovparkbackend.dto.response.BankAccountResponses;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * BankAccountService — CRUD on Partner.bankAccounts JSONB array.
 * since bank accounts share lifecycle with Partner (max 1-2 records).
 */
public interface BankAccountService {

    List<BankAccountResponses.BankAccountDetail> listBankAccounts(Integer partnerId);

    /**
     * Danh sách bank ACTIVE để chọn nhận tiền, của chủ tài khoản do
     * {@link #resolvePaymentBankOwnerId} chọn. Index giữ nguyên vị trí trong list
     * gốc để snapshot khớp. Dùng cho dropdown thanh toán (confirm registration,
     * top-up MoovPass).
     */
    List<BankAccountResponses.BankAccountDetail> listActiveForPayment(Integer partnerId);

    /**
     * Partner THỰC SỰ sở hữu tài khoản nhận tiền khi {@code partnerId} thu học phí:
     * zone đã khai STK active riêng VÀ còn được root uỷ quyền
     * {@code MANAGE_BANK_ACCOUNTS} → chính nó; ngược lại → root (parentId). Gỡ uỷ
     * quyền là tiền đổi hướng ngay (L2), không chỉ ẩn menu.
     *
     * <p>WHY tách ra thành method công khai thay vì để mỗi caller tự suy: kết quả này
     * quyết định TIỀN VỀ TÀI KHOẢN AI, nên chỗ nào cần biết chủ tài khoản (duyệt ảnh
     * chuyển khoản tay) phải dùng đúng cùng một quy tắc với chỗ hiển thị STK cho phụ
     * huynh ({@link #listActiveForPayment}). Hai bản sao của quy tắc này lệch nhau là
     * định tuyến duyệt tiền sai người.</p>
     */
    Integer resolvePaymentBankOwnerId(Integer partnerId);

    /**
     * L5: node đang GIỮ tiền của 1 khoản thu TAY mà {@code collectingNodeId} ghi nhận
     * ({@code collectingNodeId} = đúng node đã dùng để liệt kê STK trên form):
     * chuyển khoản → chủ STK ({@link #resolvePaymentBankOwnerId}); tiền mặt → chính node
     * thu tại quầy. Thanh toán online không đi qua đây — người giữ là chủ merchant đã tạo
     * link ({@code TuitionPaymentIntent.gatewayPartnerId}).
     */
    Integer resolveManualCustodianId(Integer collectingNodeId,
                                     com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod method);

    BankAccountResponses.BankAccountDetail getBankAccount(Integer partnerId, int index);

    void saveBankAccount(SaveBankAccountRequest request, MultipartFile qrImage, Integer partnerId);

    void deleteBankAccount(Integer partnerId, int index);

    List<BankAccountResponses.PendingBankAccountChange> listPendingChanges(Integer rootPartnerId);

    void approvePendingChange(Integer rootPartnerId, Integer branchId);

    void rejectPendingChange(Integer rootPartnerId, Integer branchId);
}
