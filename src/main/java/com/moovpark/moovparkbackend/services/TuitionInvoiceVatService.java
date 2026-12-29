package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Phụ huynh xin hoá đơn VAT (công ty) cho khoản học phí ĐÃ TRẢ (UAT 6.4.2).
 *
 * <p>WHY một service riêng thay vì thêm vào {@code TuitionChargeService}? Việc xin VAT chỉ chạm vào
 * {@code Invoice}, không chạm luồng thu tiền. Tách ra giữ {@code TuitionChargeServiceImpl} (đã rất lớn)
 * không phải thêm dependency, và đặt đúng chỗ cho logic giống {@code PointReceiptService.requestCompanyInvoice}.</p>
 *
 * <p>Quyền sở hữu khoản và điều kiện "đã trả" được kiểm bởi {@link TuitionChargeService#paidInvoiceIdForParent}
 * — cùng đường với tải biên lai, nên phụ huynh không thể xin VAT cho khoản của người khác.</p>
 */
@Service
@RequiredArgsConstructor
public class TuitionInvoiceVatService {

    public record Request(
            @NotBlank @Size(max = 200) String companyName,
            @NotBlank @Size(max = 50) String taxCode,
            @NotBlank @Size(max = 300) String address,
            @NotBlank @Email @Size(max = 200) String email) {}

    /** Trạng thái VAT của một khoản đã trả; {@code einvoiceStatus} = NONE | PENDING | ISSUED | FAILED; {@code einvoiceNumber} chỉ có khi đã xuất. */
    public record State(Integer chargeId, boolean requested, String einvoiceStatus, String einvoiceNumber) {}

    private final TuitionChargeService charges;
    private final TuitionChargeRepository chargeRepository;
    private final InvoiceRepository invoices;
    private final PartnerRepository partners;

    @Transactional
    public State request(Integer chargeId, Integer parentId, Request request) {
        Integer invoiceId = charges.paidInvoiceIdForParent(chargeId, parentId);
        var invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found for charge " + chargeId));
        // Đã xuất hoá đơn điện tử thì thông tin người mua không được đổi nữa (muốn sửa phải xuất lại ở phía trung tâm).
        if ("ISSUED".equals(invoice.getEinvoiceStatus())) {
            throw new BusinessException("VAT_INVOICE_ALREADY_ISSUED", "The VAT invoice was already issued.");
        }
        // TC-E-03: same rule as confirm-invoice, by the selling node's country (root's when the branch has none).
        com.moovpark.moovparkbackend.utils.TaxCodeValidator.assertValid(true, request.taxCode(),
                countryOf(invoice.getPartnerId()));
        // Được gửi lại khi còn PENDING: phụ huynh nhập sai mã số thuế thì sửa được trước khi kế toán xử lý.
        invoice.setInvoiceRequested(true);
        invoice.setInvoiceRequestedAt(LocalDateTime.now());
        invoice.setCompanyName(request.companyName().trim());
        invoice.setTaxCode(request.taxCode().trim());
        invoice.setInvoiceAddress(request.address().trim());
        invoice.setInvoiceEmail(request.email().trim());
        invoice.setEinvoiceStatus("PENDING");
        invoices.save(invoice);
        return new State(chargeId, true, "PENDING", null);
    }

    private String countryOf(Integer partnerId) {
        var node = partnerId == null ? null : partners.findById(partnerId).orElse(null);
        if (node == null) return null;
        if ((node.getCountry() == null || node.getCountry().isBlank()) && node.getParentId() != null) {
            return partners.findById(node.getParentId()).map(p -> p.getCountry()).orElse(null);
        }
        return node.getCountry();
    }

    /** Trạng thái VAT của mọi khoản đã trả của phụ huynh — app ghép vào danh sách biên lai. */
    @Transactional(readOnly = true)
    public List<State> statesForParent(Integer parentId) {
        return chargeRepository.findByParentIdAndStatusOrderByCreatedAtDesc(parentId, TuitionChargeStatus.PAID).stream()
                .filter(c -> c.getInvoiceId() != null)
                .map(c -> invoices.findById(c.getInvoiceId())
                        .map(i -> new State(c.getId(), Boolean.TRUE.equals(i.getInvoiceRequested()),
                                i.getEinvoiceStatus() == null ? "NONE" : i.getEinvoiceStatus(), i.getEinvoiceNumber()))
                        .orElse(new State(c.getId(), false, "NONE", null)))
                .toList();
    }
}
