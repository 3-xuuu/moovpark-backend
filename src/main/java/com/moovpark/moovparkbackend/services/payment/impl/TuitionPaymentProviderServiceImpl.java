package com.moovpark.moovparkbackend.services.payment.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SavePayOsRequest;
import com.moovpark.moovparkbackend.dto.response.TuitionPaymentProviderResponses.ProviderStatus;
import com.moovpark.moovparkbackend.models.PartnerPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.repositories.PartnerPaymentProviderRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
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
    private final PartnerRepository partnerRepository;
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
     */
    @Override
    @Transactional(readOnly = true)
    public ProviderStatus getStatus(Integer partnerId) {
        String webhookUrl = buildWebhookUrl(partnerId);
        return repository.findByPartnerId(partnerId)
                .map(p -> new ProviderStatus(true, p.getProvider().name(), p.getClientId(), webhookUrl, false))
                .orElseGet(() -> resolveParentId(partnerId)
                        .flatMap(repository::findByPartnerId)
                        .map(rootCfg -> ProviderStatus.inherited(rootCfg.getProvider().name(), webhookUrl))
                        .orElseGet(() -> ProviderStatus.notConfigured(webhookUrl)));
    }

    private java.util.Optional<Integer> resolveParentId(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .map(com.moovpark.moovparkbackend.models.Partner::getParentId)
                .filter(java.util.Objects::nonNull);
    }

    /**
     * WHY dựng URL ở service (server), không để FE tự ghép?
     * -> FE không có nguồn đáng tin cho "đúng partnerId backend sẽ dùng" —
     *    JWT có nhiều field partnerId-like (branch, center...) dễ nhầm. Server
     *    ĐÃ resolve đúng partnerId (tham số method này) nên tự ghép URL ở đây
     *    loại hẳn khả năng FE hiển thị nhầm URL cho center.
     */
    private String buildWebhookUrl(Integer partnerId) {
        return backendPublicBaseUrl + "/api/partner/tuition-payment-provider/webhook/payos/" + partnerId;
    }

    @Override
    @Transactional
    public void savePayOs(Integer partnerId, SavePayOsRequest request) {
        String encrypted = encryptSensitiveFields(request.apiKey(), request.checksumKey());

        PartnerPaymentProvider entity = repository.findByPartnerId(partnerId).orElseGet(() -> {
            PartnerPaymentProvider p = new PartnerPaymentProvider();
            p.setPartnerId(partnerId);
            return p;
        });
        entity.setProvider(TuitionPaymentProvider.PAYOS);
        entity.setClientId(request.clientId());
        entity.setCredentialsEnc(encrypted);
        entity.setStatus("ACTIVE");
        repository.save(entity);

        log.info("Tuition payment provider saved: partnerId={}, provider=PAYOS", partnerId);
    }

    @Override
    @Transactional
    public void delete(Integer partnerId) {
        repository.deleteByPartnerId(partnerId);
        log.info("Tuition payment provider removed: partnerId={}", partnerId);
    }

    private String encryptSensitiveFields(String apiKey, String checksumKey) {
        try {
            String json = objectMapper.writeValueAsString(Map.of(
                    PayOsGateway.CredentialKeys.API_KEY, apiKey,
                    PayOsGateway.CredentialKeys.CHECKSUM_KEY, checksumKey));
            return cipher.encrypt(json);
        } catch (Exception ex) {
            throw new IllegalStateException("Không mã hoá được credential thanh toán", ex);
        }
    }
}
