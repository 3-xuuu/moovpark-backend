package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.UnappliedPaymentResponses.Row;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.UnappliedPayment;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.repositories.UnappliedPaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tiền đã vào cổng nhưng không áp được vào nguồn (đơn đăng ký / phiếu thu...) — docs/VONG_DOI_HOC_VIEN_PLAN.md B3.
 *
 * <p>WHY phải có chỗ ghi riêng: webhook luôn trả 200 cho vendor (tránh retry storm) và dispatcher chỉ nhận lại một
 * {@code boolean}. Trước đây {@code false} chỉ để lại một dòng log — phụ huynh đã bị trừ tiền, không có hoá đơn,
 * không ai biết. Giờ mỗi khoản như vậy thành một dòng OPEN và kế toán được báo.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UnappliedPaymentService {

    private static final Set<String> RESOLUTIONS = Set.of(
            UnappliedPayment.RESOLUTION_HANDLED_MANUALLY, UnappliedPayment.RESOLUTION_REFUNDED_OUTSIDE);

    private final UnappliedPaymentRepository repository;
    private final TuitionPaymentIntentRepository intentRepository;
    private final PartnerRepository partnerRepository;
    private final NotificationService notificationService;

    /**
     * Ghi một khoản không áp được. Idempotent theo (intent, mã giao dịch): vendor gửi lại webhook và job đối soát
     * chạy lại không đẻ thêm dòng.
     *
     * <p>REQUIRES_NEW: chạy trong transaction riêng để một lỗi ghi sổ (vd. 2 webhook trùng đụng unique index) không
     * kéo transaction của caller (job đối soát) vào rollback-only. Caller PHẢI bắt ngoại lệ — ghi sổ hỏng không được
     * làm hỏng đường webhook (vốn luôn phải trả 200); xem {@code TuitionPaymentApplyDispatcher}.</p>
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void record(Long intentId, long paidAmountVendor, String transactionId, String providerTag) {
        TuitionPaymentIntent intent = intentRepository.findById(intentId).orElse(null);
        if (intent == null || intent.getStatus() == TuitionPaymentIntentStatus.PAID) return;

        boolean exists = transactionId == null
                ? repository.existsByIntentIdAndTransactionIdIsNull(intentId)
                : repository.existsByIntentIdAndTransactionId(intentId, transactionId);
        if (exists) return;

        String reason = intent.getStatus() == TuitionPaymentIntentStatus.CANCELLED
                ? UnappliedPayment.REASON_INTENT_CANCELLED
                : UnappliedPayment.REASON_NOT_APPLIED;

        repository.save(UnappliedPayment.builder()
                .partnerId(intent.getPartnerId())
                .intentId(intentId)
                .sourceType(intent.getSourceType())
                .sourceRefId(intent.getSourceRefId())
                .providerTag(providerTag)
                .transactionId(transactionId)
                .paidAmountVendor(paidAmountVendor)
                .expectedAmount(intent.getAmount())
                .currencyCode(intent.getCurrencyCode())
                .reason(reason)
                .build());

        log.warn("Tiền chưa áp được: intent={}, source={}#{}, reason={}, txn={}, vendorAmount={}",
                intentId, intent.getSourceType(), intent.getSourceRefId(), reason, transactionId, paidAmountVendor);

        // Báo kế toán + chủ trường. notifyStaffRole tự chạy sau commit và nuốt lỗi.
        notificationService.notifyStaffRole(rootOf(intent.getPartnerId()), StaffRole.ACCOUNTANT,
                StaffNotice.PAYMENT_UNAPPLIED,
                "%s %s · #%d (%s)".formatted(intent.getAmount().stripTrailingZeros().toPlainString(),
                        intent.getCurrencyCode(), intentId, providerTag),
                "/admin/transactions?tab=unapplied");
    }

    @Transactional(readOnly = true)
    public Page<Row> list(List<Integer> scopeNodeIds, String status, Pageable pageable) {
        Page<UnappliedPayment> page = status == null
                ? repository.findByPartnerIdInOrderByCreatedAtDesc(scopeNodeIds, pageable)
                : repository.findByPartnerIdInAndStatusOrderByCreatedAtDesc(scopeNodeIds, status, pageable);

        // 1 query lấy tên node cho cả trang, không query trong vòng lặp dòng.
        Map<Integer, String> names = partnerRepository
                .findAllById(page.getContent().stream().map(UnappliedPayment::getPartnerId).distinct().toList())
                .stream().collect(Collectors.toMap(Partner::getId, Partner::getName, (a, b) -> a));
        return page.map(p -> toRow(p, names.get(p.getPartnerId())));
    }

    @Transactional(readOnly = true)
    public long countOpen(List<Integer> scopeNodeIds) {
        return repository.countByPartnerIdInAndStatus(scopeNodeIds, UnappliedPayment.STATUS_OPEN);
    }

    /** Đóng một khoản. Chỉ khoản OPEN trong phạm vi caller; ghi chú bắt buộc (dấu vết kiểm toán). */
    @Transactional
    public Row resolve(Integer id, List<Integer> scopeNodeIds, String resolution, String note, Integer userId) {
        if (resolution == null || !RESOLUTIONS.contains(resolution)) {
            throw new BusinessException("Resolution must be HANDLED_MANUALLY or REFUNDED_OUTSIDE.");
        }
        if (note == null || note.isBlank()) {
            throw new BusinessException("A note is required to close an unapplied payment.");
        }
        UnappliedPayment payment = repository.findById(id)
                .filter(p -> scopeNodeIds.contains(p.getPartnerId()))
                .orElseThrow(() -> new ResourceNotFoundException("Unapplied payment not found."));
        if (!UnappliedPayment.STATUS_OPEN.equals(payment.getStatus())) {
            throw new BusinessException("This payment has already been resolved.");
        }
        payment.setStatus(UnappliedPayment.STATUS_RESOLVED);
        payment.setResolution(resolution);
        payment.setResolutionNote(note.strip());
        payment.setResolvedBy(userId);
        payment.setResolvedAt(LocalDateTime.now());
        repository.save(payment);
        String name = partnerRepository.findById(payment.getPartnerId()).map(Partner::getName).orElse(null);
        return toRow(payment, name);
    }

    private Row toRow(UnappliedPayment p, String partnerName) {
        return new Row(p.getId(), p.getPartnerId(), partnerName, p.getIntentId(),
                p.getSourceType().name(), p.getSourceRefId(), p.getProviderTag(), p.getTransactionId(),
                p.getPaidAmountVendor(), p.getExpectedAmount(), p.getCurrencyCode(), p.getReason(),
                p.getStatus(), p.getResolution(), p.getResolutionNote(), p.getCreatedAt(), p.getResolvedAt());
    }

    private Integer rootOf(Integer nodeId) {
        return partnerRepository.findById(nodeId)
                .map(p -> p.getParentId() != null ? p.getParentId() : p.getId())
                .orElse(nodeId);
    }
}
