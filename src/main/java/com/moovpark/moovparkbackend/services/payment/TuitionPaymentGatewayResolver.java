package com.moovpark.moovparkbackend.services.payment;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.PartnerPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.repositories.PartnerPaymentProviderRepository;
import com.moovpark.moovparkbackend.services.payment.impl.PayOsGateway;
import com.moovpark.moovparkbackend.utils.TokenCipher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * TuitionPaymentGatewayResolver — chọn {@link TuitionPaymentGateway} + giải
 * mã credential theo PARTNER (KHÔNG theo country như
 * {@link PaymentGatewayResolver}, vì đây là merchant CỦA TỪNG CENTER, không
 * phải của MoovPark — xem TuitionPaymentGateway javadoc).
 *
 * WHY constructor injection List<TuitionPaymentGateway>?
 * -> Giống PaymentGatewayResolver: thêm vendor mới (SePayGateway...) chỉ cần
 *    @Component implements interface, KHÔNG sửa resolver.
 */
@Component
@Slf4j
public class TuitionPaymentGatewayResolver {

    private final Map<TuitionPaymentProvider, TuitionPaymentGateway> gateways;
    private final PartnerPaymentProviderRepository providerRepository;
    private final TokenCipher cipher;
    private final ObjectMapper objectMapper;

    public TuitionPaymentGatewayResolver(List<TuitionPaymentGateway> implementations,
                                          PartnerPaymentProviderRepository providerRepository,
                                          TokenCipher cipher,
                                          ObjectMapper objectMapper) {
        this.gateways = implementations.stream()
                .collect(Collectors.toMap(TuitionPaymentGateway::provider, Function.identity()));
        this.providerRepository = providerRepository;
        this.cipher = cipher;
        this.objectMapper = objectMapper;
        log.info("Registered tuition payment gateways: {}", gateways.keySet());
    }

    /** Gateway đã resolve + credential đã giải mã sẵn, gói chung để caller không tự lo thứ tự gọi. */
    public record Resolved(TuitionPaymentGateway gateway, Map<String, String> credentials) {}

    public Resolved resolveFor(Integer partnerId) {
        PartnerPaymentProvider config = providerRepository.findByPartnerId(partnerId)
                .orElseThrow(() -> new BusinessException("Trung tâm chưa kết nối cổng thu học phí nào."));
        if (!"ACTIVE".equalsIgnoreCase(config.getStatus())) {
            throw new BusinessException("Cổng thu học phí đang tạm ngưng.");
        }
        TuitionPaymentGateway gateway = gateways.get(config.getProvider());
        if (gateway == null) {
            throw new BusinessException("Vendor " + config.getProvider() + " chưa được hỗ trợ.");
        }
        return new Resolved(gateway, buildCredentials(config));
    }

    /**
     * WHY merge clientId (plaintext, cột riêng) vào map giải mã từ credentials_enc?
     * -> Xem migration V20260816_02: client_id KHÔNG nằm trong blob mã hoá
     *    (không nhạy cảm bằng api-key/checksum-key). Gateway (PayOsGateway
     *    .buildClient) đọc CẢ 3 field từ 1 map duy nhất — resolver là nơi
     *    ghép lại, gateway không cần biết field nào mã hoá field nào không.
     */
    private Map<String, String> buildCredentials(PartnerPaymentProvider config) {
        Map<String, String> merged = new HashMap<>(decryptSensitiveFields(config.getCredentialsEnc()));
        merged.put(PayOsGateway.CredentialKeys.CLIENT_ID, config.getClientId());
        return merged;
    }

    private Map<String, String> decryptSensitiveFields(String credentialsEnc) {
        try {
            String json = cipher.decrypt(credentialsEnc);
            return objectMapper.readValue(json, new TypeReference<Map<String, String>>() {});
        } catch (Exception ex) {
            log.error("Không giải mã được credential thanh toán học phí", ex);
            throw new IllegalStateException("Không giải mã được credential thanh toán học phí", ex);
        }
    }
}
