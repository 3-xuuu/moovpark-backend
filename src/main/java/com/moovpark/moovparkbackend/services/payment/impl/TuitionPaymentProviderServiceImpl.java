package com.moovpark.moovparkbackend.services.payment.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SavePayOsRequest;
import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SaveStripeRequest;
import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SaveVnPayRequest;
import com.moovpark.moovparkbackend.dto.response.TuitionPaymentProviderResponses.ProviderStatus;
import com.moovpark.moovparkbackend.models.PartnerPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.repositories.PartnerPaymentProviderRepository;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentProviderService;
import com.moovpark.moovparkbackend.utils.TokenCipher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Xem hợp đồng ở {@link TuitionPaymentProviderService}.
 *
 * <p>apiKey/checksumKey CHỈ tồn tại ở dạng mã hoá trong DB (TokenCipher,
 * AES-GCM) và KHÔNG BAO GIỜ được đọc ngược lại để trả cho FE — chỉ
 * {@link com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver}
 * giải mã, và chỉ để gọi PayOS server-to-server.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TuitionPaymentProviderServiceImpl implements TuitionPaymentProviderService {

    private final PartnerPaymentProviderRepository repository;
    private final TuitionPaymentGatewayResolver gatewayResolver;
    private final TokenCipher cipher;
    private final ObjectMapper objectMapper;

    @Value("${app.backend.public-base-url}")
    private String backendPublicBaseUrl;

    /**
     * WHY phải kiểm tra cả cổng của root khi chi nhánh chưa tự kết nối?
     * -> {@code TuitionPaymentGatewayResolver.resolveFor} fallback zone→root, nên
     *    chi nhánh chưa kết nối VẪN thu online được — chỉ là tiền về tài khoản
     *    root. Nếu ở đây chỉ trả "chưa cấu hình", màn hình sẽ nói sai hoàn toàn
     *    về thứ đang thật sự xảy ra với tiền của họ.
     *
     * WHY đọc qua {@code findCollectingConfig} thay vì tự tra bảng?
     * -> Chi nhánh bị gỡ quyền {@code MANAGE_PAYMENT_PROVIDER} vẫn còn dòng cấu hình
     *    cũ, nhưng tiền đã về cổng root (L2). Màn hình phải báo đúng nơi tiền về, nên
     *    dùng CHÍNH luật định tuyến chứ không chép lại.
     */
    @Override
    @Transactional(readOnly = true)
    public ProviderStatus getStatus(Integer partnerId) {
        Map<String, String> webhookUrls = buildWebhookUrls(partnerId);
        String defaultUrl = webhookUrls.get(TuitionPaymentProvider.PAYOS.name());
        // WHY lọc ACTIVE: findCollectingConfig còn trả cấu hình DISCONNECTED (để webhook của intent đang
        // chạy vẫn xác minh được). Trạng thái hiển thị cho staff phải là "chưa kết nối" sau khi ngắt.
        return gatewayResolver.findCollectingConfig(partnerId)
                .filter(cfg -> "ACTIVE".equalsIgnoreCase(cfg.getStatus()))
                .map(cfg -> partnerId.equals(cfg.getPartnerId())
                        ? new ProviderStatus(true, cfg.getProvider().name(), cfg.getClientId(),
                                // URL của ĐÚNG vendor center đang dùng — không phải PayOS mặc định.
                                webhookUrls.getOrDefault(cfg.getProvider().name(), defaultUrl), false, webhookUrls)
                        : ProviderStatus.inherited(cfg.getProvider().name(),
                                webhookUrls.getOrDefault(cfg.getProvider().name(), defaultUrl), webhookUrls))
                .orElseGet(() -> ProviderStatus.notConfigured(defaultUrl, webhookUrls));
    }

    /**
     * WHY dựng URL ở service (server), không để FE tự ghép?
     * -> FE không có nguồn đáng tin cho "đúng partnerId backend sẽ dùng" —
     *    JWT có nhiều field partnerId-like (branch, center...) dễ nhầm. Server
     *    ĐÃ resolve đúng partnerId (tham số method này) nên tự ghép URL ở đây
     *    loại hẳn khả năng FE hiển thị nhầm URL cho center.
     */
    private Map<String, String> buildWebhookUrls(Integer partnerId) {
        String base = backendPublicBaseUrl + "/api/partner/tuition-payment-provider/webhook/";
        return Map.of(
                TuitionPaymentProvider.PAYOS.name(), base + "payos/" + partnerId,
                TuitionPaymentProvider.VNPAY.name(), base + "vnpay/" + partnerId,
                TuitionPaymentProvider.STRIPE.name(), base + "stripe/" + partnerId);
    }

    @Override
    @Transactional
    public void savePayOs(Integer partnerId, SavePayOsRequest request) {
        upsert(partnerId, TuitionPaymentProvider.PAYOS, request.clientId(), Map.of(
                PayOsGateway.CredentialKeys.API_KEY, request.apiKey(),
                PayOsGateway.CredentialKeys.CHECKSUM_KEY, request.checksumKey()));
    }

    /**
     * WHY publishableKey đi vào cột client_id chứ không phải secretKey?
     * -> Cột đó được đọc ngược ra cho FE hiển thị (xem {@link #getStatus}). Đặt secret
     *    key vào đó là lộ khoá thu tiền của center ngay trên màn hình cấu hình.
     */
    @Override
    @Transactional
    public void saveStripe(Integer partnerId, SaveStripeRequest request) {
        upsert(partnerId, TuitionPaymentProvider.STRIPE, request.publishableKey(), Map.of(
                StripeTuitionGateway.CredentialKeys.SECRET_KEY, request.secretKey(),
                StripeTuitionGateway.CredentialKeys.WEBHOOK_SECRET, request.webhookSecret()));
    }

    @Override
    @Transactional
    public void saveVnPay(Integer partnerId, SaveVnPayRequest request) {
        // tmnCode đi vào cột client_id (định danh merchant công khai, mirror vai trò
        // của PayOS clientId); chỉ hashSecret là bí mật nên mới vào blob mã hoá.
        upsert(partnerId, TuitionPaymentProvider.VNPAY, request.tmnCode(), Map.of(
                VnPayTuitionGateway.CredentialKeys.HASH_SECRET, request.hashSecret()));
    }

    /**
     * Ghi đè cấu hình vendor của 1 partner.
     *
     * <p><b>WHY ghi đè thay vì thêm dòng mới?</b> Bảng ràng buộc UNIQUE(partner_id) —
     * một center chỉ dùng một cổng thu học phí tại một thời điểm (xem migration
     * V20260816_02). Đổi từ PayOS sang VNPAY là thay hẳn cấu hình cũ, không chạy
     * song song hai vendor cho cùng một dòng tiền.</p>
     *
     * <p><b>GOTCHA:</b> credential cũ của vendor cũ bị ghi đè và KHÔNG khôi phục được
     * (đã mã hoá, không lưu lịch sử). Center đổi vendor rồi muốn quay lại phải nhập
     * lại key từ dashboard vendor.</p>
     */
    private void upsert(Integer partnerId, TuitionPaymentProvider provider,
                        String publicId, Map<String, String> secrets) {
        PartnerPaymentProvider entity = repository.findByPartnerId(partnerId).orElseGet(() -> {
            PartnerPaymentProvider p = new PartnerPaymentProvider();
            p.setPartnerId(partnerId);
            return p;
        });
        entity.setProvider(provider);
        entity.setClientId(publicId);
        entity.setCredentialsEnc(encryptSensitiveFields(secrets));
        entity.setStatus("ACTIVE");
        repository.save(entity);

        log.info("Tuition payment provider saved: partnerId={}, provider={}", partnerId, provider);
    }

    @Override
    @Transactional
    public void delete(Integer partnerId) {
        // TC-E-12: keep encrypted credentials while old payment intents may still be
        // verified by webhook; new links are blocked because the status is no longer ACTIVE.
        repository.findByPartnerId(partnerId).ifPresent(config -> {
            config.setStatus("DISCONNECTED");
            repository.save(config);
        });
        log.info("Tuition payment provider disconnected: partnerId={}", partnerId);
    }

    private String encryptSensitiveFields(Map<String, String> secrets) {
        try {
            String json = objectMapper.writeValueAsString(secrets);
            return cipher.encrypt(json);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not encrypt the payment credentials", ex);
        }
    }
}
