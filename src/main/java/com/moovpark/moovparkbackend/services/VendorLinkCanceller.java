package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

/**
 * Huỷ link thanh toán phía vendor (PayOS / Stripe) cho các link đã bị huỷ ở phía ta (docs/VONG_DOI_HOC_VIEN_PLAN.md B3). Trước đây
 * chỉ huỷ phía ta: phụ huynh còn mở link cũ vẫn trả được, tiền vào cổng mà đơn không còn chờ tiền và phải xử lý tay ở "tiền chưa
 * áp được".
 *
 * <h2>Vì sao chạy sau khi commit</h2>
 * <p>Lời gọi vendor là I/O mạng chậm; chạy trong transaction nghiệp vụ thì giữ khoá dòng đơn / phiếu thu suốt thời gian đó và một
 * lỗi mạng có thể kéo cả transaction xuống. Link phía ta đã CANCELLED nên webhook trả tiền muộn vẫn vào sổ "chưa áp được" —
 * việc huỷ phía vendor là phòng ngừa, không phải điều kiện đúng đắn của nghiệp vụ, nên mọi lỗi chỉ được ghi log.</p>
 *
 * <p>Sau commit còn kiểm lại trạng thái từng link: link đang được áp thanh toán trong chính transaction này bị đặt CANCELLED rồi
 * PAID ngay sau đó (xem {@link RegistrationPaymentCleanup#cancelPendingIntents}); link đã PAID thì không được huỷ.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class VendorLinkCanceller {

    private final TuitionPaymentIntentRepository intentRepository;
    private final TuitionPaymentGatewayResolver gatewayResolver;

    /** Huỷ các link {@code intentIds} phía vendor sau khi transaction hiện tại commit (chạy ngay nếu không có transaction). */
    public void cancelAfterCommit(List<Long> intentIds) {
        if (intentIds == null || intentIds.isEmpty()) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cancelNow(intentIds);
                }
            });
        } else {
            cancelNow(intentIds);
        }
    }

    void cancelNow(List<Long> intentIds) {
        for (Long id : intentIds) {
            try {
                TuitionPaymentIntent intent = intentRepository.findById(id).orElse(null);
                if (intent == null || intent.getStatus() != TuitionPaymentIntentStatus.CANCELLED) continue;
                // Link tạo trước V7 không ghi merchant nhận tiền nên không biết credential nào để huỷ.
                if (intent.getGatewayPartnerId() == null) continue;
                var resolved = gatewayResolver.resolveForWebhook(intent.getGatewayPartnerId());
                // Trung tâm đã đổi sang cổng khác kể từ lúc tạo link: không có credential của đúng vendor để huỷ.
                if (resolved.gateway().provider() != intent.getProvider()) continue;
                resolved.gateway().cancelCheckout(String.valueOf(intent.getId()), intent.getPaymentLinkId(), resolved.credentials());
            } catch (Exception ex) {
                log.warn("Could not cancel the vendor payment link of intent {}: {}", id, ex.getMessage());
            }
        }
    }
}
