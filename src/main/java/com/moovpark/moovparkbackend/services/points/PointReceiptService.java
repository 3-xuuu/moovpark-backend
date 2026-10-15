package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.TenantClock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PointReceiptService {

    public record Seller(String legalName, String taxCode, String address, String phone, String email,
                         String receiptFooter) {}
    /** {@code options}: mỗi phần tử một nhóm đã chọn, dạng "Size: L" / "Topping: Trân châu, Thạch" (tên LÚC BÁN). */
    public record Line(String name, int unitPoints, int quantity, int totalPoints, List<String> options, String note) {}
    public record CompanyInvoice(boolean requested, String status, String number) {}
    public record CompanyInvoiceRequest(String companyName, String taxCode, String address, String email) {}
    public record ReceiptView(String kind, String receiptNo, String status, boolean copy, LocalDateTime issuedAt,
                              Seller seller, String counter, String staff, String customer, String currency,
                              BigDecimal faceValue, String unitName, PointType pointType, List<Line> lines,
                              int totalPoints, BigDecimal totalMoney, Integer balanceAfter, String packageName,
                              String paymentMethod, BigDecimal vatRate, BigDecimal netAmount, BigDecimal vatAmount,
                              String noteCode, CompanyInvoice companyInvoice) {}

    private final PointOrderRepository orderRepository;
    private final PointOrderItemRepository itemRepository;
    private final PointTopupRepository topupRepository;
    private final PointWalletRepository walletRepository;
    private final PointLedgerEntryRepository ledgerRepository;
    private final PointProgramRepository programRepository;
    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final FinanceSettingsService financeSettingsService;
    private final PointOwnerResolver ownerResolver;
    private final TenantClock tenantClock;

    @Transactional(readOnly = true)
    public ReceiptView staffOrder(CallerContext ctx, Integer userId, Integer id, boolean copy) {
        PointOrder order = orderRepository.findById(id)
                .filter(o -> o.getRootPartnerId().equals(ctx.rootId()))
                .orElseThrow(() -> new ResourceNotFoundException("Point order not found: #" + id));
        assertStaffMayView(ctx, userId, order.getStaffUserId(), order.getSellerNodeId(), order.getCreatedAt());
        return orderView(order, copy);
    }

    @Transactional(readOnly = true)
    public ReceiptView staffTopup(CallerContext ctx, Integer userId, Integer id, boolean copy) {
        PointTopup topup = topupRepository.findById(id)
                .filter(t -> t.getRootPartnerId().equals(ctx.rootId()))
                .orElseThrow(() -> new ResourceNotFoundException("Point top-up not found: #" + id));
        if (!ctx.isOwner() && ctx.role() != com.moovpark.moovparkbackend.models.enums.StaffRole.ACCOUNTANT
                && !userId.equals(topup.getCreatedByUserId())) {
            throw new ForbiddenException("This receipt is outside your counter scope.");
        }
        return topupView(topup, copy);
    }

    @Transactional(readOnly = true)
    public ReceiptView search(CallerContext ctx, Integer userId, String receiptNo, boolean copy) {
        String number = receiptNo == null ? "" : receiptNo.trim().toUpperCase();
        var order = orderRepository.findByRootPartnerIdAndReceiptNo(ctx.rootId(), number);
        if (order.isPresent()) {
            assertStaffMayView(ctx, userId, order.get().getStaffUserId(), order.get().getSellerNodeId(), order.get().getCreatedAt());
            return orderView(order.get(), copy);
        }
        var topup = topupRepository.findByRootPartnerIdAndReceiptNo(ctx.rootId(), number)
                .orElseThrow(() -> new ResourceNotFoundException("Receipt not found: " + number));
        if (!ctx.isOwner() && ctx.role() != com.moovpark.moovparkbackend.models.enums.StaffRole.ACCOUNTANT
                && !userId.equals(topup.getCreatedByUserId())) throw new ForbiddenException("Receipt is outside your scope.");
        return topupView(topup, copy);
    }

    @Transactional(readOnly = true)
    public ReceiptView appOrder(PointOwnerResolver.Owner owner, Integer id) {
        PointOrder order = ownedOrder(owner, id);
        return orderView(order, false);
    }

    @Transactional(readOnly = true)
    public ReceiptView appTopup(PointOwnerResolver.Owner owner, Integer id) {
        PointTopup topup = topupRepository.findById(id)
                .filter(t -> ownedWallet(owner, t.getWalletId()))
                .orElseThrow(() -> new ResourceNotFoundException("Point top-up not found: #" + id));
        return topupView(topup, false);
    }

    @Transactional
    public ReceiptView requestCompanyInvoice(PointOwnerResolver.Owner owner, Integer id, CompanyInvoiceRequest request) {
        PointTopup topup = topupRepository.findById(id)
                .filter(t -> ownedWallet(owner, t.getWalletId()))
                .orElseThrow(() -> new ResourceNotFoundException("Point top-up not found: #" + id));
        requestCompanyInvoice(topup, request);
        return topupView(topup, false);
    }

    @Transactional
    public ReceiptView requestCompanyInvoice(CallerContext ctx, Integer userId, Integer id, CompanyInvoiceRequest request) {
        PointTopup topup = topupRepository.findById(id)
                .filter(t -> t.getRootPartnerId().equals(ctx.rootId()))
                .orElseThrow(() -> new ResourceNotFoundException("Point top-up not found: #" + id));
        if (!ctx.isOwner() && ctx.role() != com.moovpark.moovparkbackend.models.enums.StaffRole.ACCOUNTANT
                && !userId.equals(topup.getCreatedByUserId())) throw new ForbiddenException("Top-up is outside your scope.");
        requestCompanyInvoice(topup, request);
        return topupView(topup, false);
    }

    private void requestCompanyInvoice(PointTopup topup, CompanyInvoiceRequest request) {
        if (topup.getReceiptNo() == null) throw new BusinessException("Only paid top-ups have company invoices.");
        Invoice invoice = invoiceRepository.findByPointTopupIdIn(List.of(topup.getId())).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Top-up invoice not found: #" + topup.getId()));
        if ("ISSUED".equals(invoice.getEinvoiceStatus())) throw new BusinessException("Invoice was already issued.");
        if (request == null || blank(request.companyName()) || blank(request.taxCode()) || blank(request.address()) || blank(request.email())) {
            throw new BusinessException("Company name, tax code, address and email are required.");
        }
        invoice.setInvoiceRequested(true);
        invoice.setInvoiceRequestedAt(LocalDateTime.now());
        invoice.setCompanyName(request.companyName().trim());
        invoice.setTaxCode(request.taxCode().trim());
        invoice.setInvoiceAddress(request.address().trim());
        invoice.setInvoiceEmail(request.email().trim());
        invoice.setEinvoiceStatus("PENDING");
        invoiceRepository.save(invoice);
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }

    /** Snapshot size / topping → nhãn in được. Dùng tên đã chụp lúc bán nên sửa danh mục không đổi biên nhận cũ. */
    static List<String> optionLabels(com.fasterxml.jackson.databind.JsonNode snapshot) {
        if (snapshot == null || !snapshot.isArray()) return List.of();
        List<String> labels = new java.util.ArrayList<>();
        for (var group : snapshot) {
            List<String> names = new java.util.ArrayList<>();
            for (var choice : group.path("choices")) names.add(choice.path("name").asText());
            if (!names.isEmpty()) labels.add(group.path("groupName").asText() + ": " + String.join(", ", names));
        }
        return labels;
    }

    private PointOrder ownedOrder(PointOwnerResolver.Owner owner, Integer id) {
        return orderRepository.findById(id).filter(o -> ownedWallet(owner, o.getWalletId()))
                .orElseThrow(() -> new ResourceNotFoundException("Point order not found: #" + id));
    }

    private boolean ownedWallet(PointOwnerResolver.Owner owner, Integer walletId) {
        return walletRepository.findById(walletId)
                .filter(w -> w.getRootPartnerId().equals(owner.rootId()) && w.getOwnerType() == owner.type()
                        && w.getOwnerId().equals(owner.id())).isPresent();
    }

    private void assertStaffMayView(CallerContext ctx, Integer userId, Integer creatorId, Integer sellerNodeId,
                                    LocalDateTime createdAt) {
        if (ctx.isOwner() || ctx.role() == com.moovpark.moovparkbackend.models.enums.StaffRole.ACCOUNTANT) return;
        if (ctx.role() == com.moovpark.moovparkbackend.models.enums.StaffRole.CASHIER) {
            if (userId.equals(creatorId) && createdAt != null && !createdAt.isBefore(LocalDateTime.now().minusDays(90))) return;
            throw new ForbiddenException("Cashiers may view only their own receipts from the last 90 days.");
        }
        if (userId.equals(creatorId)) return;
        if (ctx.partnerId().equals(sellerNodeId) && ctx.isOwner()) return;
        throw new ForbiddenException("This receipt is outside your counter scope.");
    }

    private ReceiptView orderView(PointOrder order, boolean copy) {
        PointProgram program = programRepository.findByRootPartnerId(order.getRootPartnerId()).orElseThrow();
        PointWallet wallet = walletRepository.findById(order.getWalletId()).orElseThrow();
        Partner counter = partnerRepository.findById(order.getSellerNodeId()).orElseThrow();
        List<Line> lines = itemRepository.findByOrderIdInOrderByIdAsc(List.of(order.getId())).stream()
                .map(i -> new Line(i.getNameSnapshot(), i.getUnitPoints(), i.getQuantity(),
                        i.getUnitPoints() * i.getQuantity(), optionLabels(i.getOptionsSnapshot()), i.getNote())).toList();
        var ledger = ledgerRepository.findFirstByWalletIdAndEntryTypeAndRefId(
                wallet.getId(), PointLedgerEntryType.REDEEM, order.getId()).orElse(null);
        Integer balanceAfter = ledger == null ? null
                : order.getPointType() == PointType.REWARD ? ledger.getBonusAfter() : ledger.getPaidAfter();
        return new ReceiptView(order.getPointType() == PointType.REWARD ? "GIFT" : "SPEND",
                order.getReceiptNo(), order.getStatus().name(), copy,
                tenantClock.toLocal(order.getRootPartnerId(), order.getCreatedAt()), seller(order.getRootPartnerId()),
                counter.getName(), userName(order.getStaffUserId()), ownerResolver.nameOf(wallet.getOwnerType(), wallet.getOwnerId()),
                order.getCurrencyCode(), program.getFaceValue(), program.getUnitName(), order.getPointType(), lines,
                order.getTotalPoints(), order.getMoneyValue(), balanceAfter, null, null, null, null, null,
                order.getPointType() == PointType.REWARD ? "PROMOTION_GIFT" : "VAT_AT_TOPUP", null);
    }

    private ReceiptView topupView(PointTopup topup, boolean copy) {
        PointProgram program = programRepository.findByRootPartnerId(topup.getRootPartnerId()).orElseThrow();
        PointWallet wallet = walletRepository.findById(topup.getWalletId()).orElseThrow();
        Invoice invoice = invoiceRepository.findByPointTopupIdIn(List.of(topup.getId())).stream().findFirst().orElse(null);
        BigDecimal vat = invoice != null ? invoice.getVatAmount() : null;
        BigDecimal net = vat != null ? topup.getAmount().subtract(vat) : null;
        var ledger = ledgerRepository.findFirstByWalletIdAndEntryTypeAndRefId(
                wallet.getId(), PointLedgerEntryType.TOPUP, topup.getId()).orElse(null);
        Integer balanceAfter = ledger != null ? ledger.getPaidAfter() : null;
        CompanyInvoice company = invoice == null ? null : new CompanyInvoice(Boolean.TRUE.equals(invoice.getInvoiceRequested()),
                invoice.getEinvoiceStatus(), invoice.getEinvoiceNumber());
        List<Line> lines = List.of(new Line(topup.getPackageNameSnapshot() != null ? topup.getPackageNameSnapshot() : "Top-up",
                topup.getPaidPoints() + topup.getBonusPoints(), 1, topup.getPaidPoints() + topup.getBonusPoints(), List.of(), null));
        return new ReceiptView("TOPUP", topup.getReceiptNo(), topup.getStatus().name(), copy,
                tenantClock.toLocal(topup.getRootPartnerId(), topup.getPaidAt() != null ? topup.getPaidAt() : topup.getCreatedAt()),
                seller(topup.getRootPartnerId()), partnerRepository.findById(topup.getRootPartnerId()).map(Partner::getName).orElse(""),
                userName(topup.getCreatedByUserId()), ownerResolver.nameOf(wallet.getOwnerType(), wallet.getOwnerId()),
                topup.getCurrencyCode(), program.getFaceValue(), program.getUnitName(), PointType.PAID, lines,
                topup.getPaidPoints() + topup.getBonusPoints(), topup.getAmount(), balanceAfter,
                topup.getPackageNameSnapshot(), topup.getPaymentMethod() != null ? topup.getPaymentMethod().name() : null,
                topup.getVatRateSnapshot(), net, vat, "MONEY_RECEIPT", company);
    }

    private Seller seller(Integer rootId) {
        FinanceSettings.SellerProfile p = financeSettingsService.getSellerProfile(rootId);
        return new Seller(p.legalName(), p.taxCode(), p.address(), p.phone(), p.email(), p.receiptFooter());
    }

    private String userName(Integer id) {
        if (id == null) return null;
        return userRepository.findById(id).map(u -> u.getFullName() != null ? u.getFullName() : u.getUsername()).orElse(null);
    }
}
