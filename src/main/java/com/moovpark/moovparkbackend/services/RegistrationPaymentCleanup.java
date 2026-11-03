package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Dọn link thanh toán và phiếu thu của một đơn đăng ký khi đơn đổi trạng thái — docs/VONG_DOI_HOC_VIEN_PLAN.md B3.
 *
 * <p>WHY: trước đây không chỗ nào chuyển {@code TuitionPaymentIntent} sang CANCELLED. Đơn đã được staff xác nhận tay
 * hoặc đã huỷ thì app phụ huynh vẫn hiện "khoản cần trả"; trả thêm lần nữa thì webhook bỏ qua (đơn không còn chờ tiền)
 * và chỉ để lại một dòng log. Huỷ link ở phía mình không huỷ được link ở phía vendor, nên nếu phụ huynh vẫn trả thì
 * khoản đó rơi vào {@link UnappliedPaymentService} — lưới an toàn, không phải thay thế cho việc dọn ở đây.</p>
 *
 * <p>Link phía vendor cũng được huỷ (best-effort, sau commit) bởi {@link VendorLinkCanceller}.</p>
 *
 * <p>Các method KHÔNG tự mở transaction: chạy trong transaction của caller để huỷ link nằm cùng một commit với việc
 * đổi trạng thái đơn.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RegistrationPaymentCleanup {

    private final TuitionPaymentIntentRepository intentRepository;
    private final TuitionChargeRepository chargeRepository;
    private final VendorLinkCanceller vendorLinkCanceller;
    private final TuitionCreditHoldService tuitionCreditHolds;

    /**
     * Phụ huynh đang trong lúc trả tiền không (có link PENDING mới tạo sau {@code since})? Job hết hạn giữ chỗ dùng để
     * không nhả chỗ đúng lúc phụ huynh đang ở cổng thanh toán — nếu nhả thì tiền vào "chưa áp được".
     */
    public boolean hasRecentPendingIntent(Integer registrationId, java.time.LocalDateTime since) {
        if (intentRepository.existsBySourceTypeAndSourceRefIdAndStatusAndCreatedAtAfter(
                TuitionPaymentSourceType.REGISTRATION, registrationId, TuitionPaymentIntentStatus.PENDING, since)) {
            return true;
        }
        List<Integer> chargeIds = chargeRepository.findByRegistrationRequestId(registrationId).stream()
                .map(TuitionCharge::getId).toList();
        return !chargeIds.isEmpty() && intentRepository.existsBySourceTypeAndSourceRefIdInAndStatusAndCreatedAtAfter(
                TuitionPaymentSourceType.TUITION_CHARGE, chargeIds, TuitionPaymentIntentStatus.PENDING, since);
    }

    /**
     * Huỷ mọi link PENDING gắn với đơn: link riêng của đơn (REGISTRATION) và link của các phiếu thu của đơn
     * (TUITION_CHARGE). Dùng khi đơn được xác nhận bằng một đường khác.
     *
     * <p>Link đang được áp thanh toán cũng bị huỷ ở đây — caller của luồng online PHẢI đặt intent đó sang PAID
     * SAU lời gọi này (cả hai luồng hiện tại đều làm vậy); entity là cùng một instance trong persistence context
     * nên giá trị cuối cùng là PAID.</p>
     *
     * @return số link bị huỷ
     */
    public int cancelPendingIntents(Integer registrationId) {
        List<TuitionPaymentIntent> pending = new ArrayList<>(intentRepository
                .findBySourceTypeAndSourceRefIdOrderByCreatedAtDesc(
                        TuitionPaymentSourceType.REGISTRATION, registrationId));

        List<Integer> chargeIds = chargeRepository.findByRegistrationRequestId(registrationId).stream()
                .map(TuitionCharge::getId).toList();
        if (!chargeIds.isEmpty()) {
            pending.addAll(intentRepository.findBySourceTypeAndSourceRefIdInAndStatus(
                    TuitionPaymentSourceType.TUITION_CHARGE, chargeIds, TuitionPaymentIntentStatus.PENDING));
        }

        int cancelled = 0;
        for (TuitionPaymentIntent intent : pending) {
            if (intent.getStatus() != TuitionPaymentIntentStatus.PENDING) continue;
            tuitionCreditHolds.release(intent.getId());
            intent.setStatus(TuitionPaymentIntentStatus.CANCELLED);
            cancelled++;
        }
        if (cancelled > 0) {
            intentRepository.saveAll(pending);
            // Huỷ nốt link ở phía vendor SAU khi giao dịch này commit (không giữ khoá dòng trong lúc gọi mạng).
            vendorLinkCanceller.cancelAfterCommit(pending.stream()
                    .filter(i -> i.getStatus() == TuitionPaymentIntentStatus.CANCELLED).map(TuitionPaymentIntent::getId).toList());
            log.info("Registration {}: cancelled {} pending payment link(s)", registrationId, cancelled);
        }
        return cancelled;
    }

    /**
     * Cancel only the pending links of one charge and release their credit holds. Staff settling that charge at
     * the counter must not stay blocked by an online checkout the parent left open (P1-6).
     */
    public int cancelPendingIntentsForCharge(Integer chargeId) {
        List<TuitionPaymentIntent> pending = intentRepository.findBySourceTypeAndSourceRefIdInAndStatus(
                TuitionPaymentSourceType.TUITION_CHARGE, List.of(chargeId), TuitionPaymentIntentStatus.PENDING);
        int cancelled = 0;
        for (TuitionPaymentIntent intent : pending) {
            if (intent.getStatus() != TuitionPaymentIntentStatus.PENDING) continue;
            tuitionCreditHolds.release(intent.getId());
            intent.setStatus(TuitionPaymentIntentStatus.CANCELLED);
            cancelled++;
        }
        if (cancelled > 0) {
            intentRepository.saveAll(pending);
            vendorLinkCanceller.cancelAfterCommit(pending.stream()
                    .filter(i -> i.getStatus() == TuitionPaymentIntentStatus.CANCELLED)
                    .map(TuitionPaymentIntent::getId).toList());
            log.info("Charge {}: cancelled {} pending payment link(s) for a counter payment", chargeId, cancelled);
        }
        return cancelled;
    }

    /**
     * Huỷ phiếu thu chưa thu (DRAFT/DUE) của đơn rồi huỷ luôn các link còn chờ. Dùng khi đơn bị từ chối / huỷ / hết
     * hạn giữ chỗ — phiếu thu không còn ý nghĩa.
     *
     * @return số phiếu thu bị huỷ
     */
    public int cancelOpenChargesAndIntents(Integer registrationId) {
        int cancelled = 0;
        List<TuitionCharge> charges = chargeRepository.findByRegistrationRequestId(registrationId);
        for (TuitionCharge charge : charges) {
            if (charge.getStatus() == TuitionChargeStatus.DRAFT || charge.getStatus() == TuitionChargeStatus.DUE) {
                charge.setStatus(TuitionChargeStatus.CANCELLED);
                cancelled++;
            }
        }
        if (cancelled > 0) chargeRepository.saveAll(charges);
        cancelPendingIntents(registrationId);
        return cancelled;
    }
}
