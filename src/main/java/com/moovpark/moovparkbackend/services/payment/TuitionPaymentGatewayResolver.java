package com.moovpark.moovparkbackend.services.payment;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PartnerPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.repositories.PartnerPaymentProviderRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.payment.impl.PayOsGateway;
import com.moovpark.moovparkbackend.services.payment.impl.StripeTuitionGateway;
import com.moovpark.moovparkbackend.services.payment.impl.VnPayTuitionGateway;
import com.moovpark.moovparkbackend.utils.TokenCipher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private final PartnerRepository partnerRepository;
    private final TokenCipher cipher;
    private final ObjectMapper objectMapper;
    private final DelegationGuard delegationGuard;

    public TuitionPaymentGatewayResolver(List<TuitionPaymentGateway> implementations,
                                          PartnerPaymentProviderRepository providerRepository,
                                          PartnerRepository partnerRepository,
                                          TokenCipher cipher,
                                          ObjectMapper objectMapper,
                                          DelegationGuard delegationGuard) {
        this.gateways = implementations.stream()
                .collect(Collectors.toMap(TuitionPaymentGateway::provider, Function.identity()));
        this.providerRepository = providerRepository;
        this.partnerRepository = partnerRepository;
        this.cipher = cipher;
        this.objectMapper = objectMapper;
        this.delegationGuard = delegationGuard;
        log.info("Registered tuition payment gateways: {}", gateways.keySet());
    }

    /**
     * Gateway đã resolve + credential đã giải mã sẵn, gói chung để caller không tự lo thứ tự gọi.
     *
     * @param ownerPartnerId node sở hữu cấu hình cổng (= merchant nhận tiền). Caller tạo link
     *                       ghi giá trị này vào {@code TuitionPaymentIntent.gatewayPartnerId} (L5).
     */
    public record Resolved(TuitionPaymentGateway gateway, Map<String, String> credentials, Integer ownerPartnerId) {
        public Resolved(TuitionPaymentGateway gateway, Map<String, String> credentials) {
            this(gateway, credentials, null);
        }
    }

    /**
     * Cổng NHẬN TIỀN cho giao dịch mới của {@code partnerId} — dùng lúc tạo link thanh toán.
     *
     * <p>Chi nhánh dùng cổng riêng khi đã tự kết nối VÀ còn được root uỷ quyền
     * {@code MANAGE_PAYMENT_PROVIDER}; ngược lại rơi về cổng của root. Mirror
     * {@code BankAccountService.resolvePaymentBankOwnerId} (luồng STK tay).</p>
     *
     * <p><b>L2:</b> trước đây chỉ xét "chi nhánh có cấu hình riêng không" → root gỡ quyền
     * xong, tiền online vẫn chảy vào merchant của chi nhánh.</p>
     */
    public Resolved resolveFor(Integer partnerId) {
        return toResolved(findCollectingConfig(partnerId)
                .orElseThrow(() -> new BusinessException(TuitionPaymentGateway.ERROR_GATEWAY_UNAVAILABLE,
                        "The center has not connected any tuition payment gateway.")));
    }

    /** Cấu hình cổng đang nhận tiền cho {@code partnerId} theo luật của {@link #resolveFor}. */
    public Optional<PartnerPaymentProvider> findCollectingConfig(Integer partnerId) {
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
        Optional<PartnerPaymentProvider> own =
                delegationGuard.isDelegated(partner, DelegatedCapability.MANAGE_PAYMENT_PROVIDER)
                        ? providerRepository.findByPartnerId(partnerId)
                        : Optional.empty();
        return own.or(() -> Optional.ofNullable(partner.getParentId()).flatMap(providerRepository::findByPartnerId));
    }

    /**
     * Credential để verify webhook gửi tới {@code /webhook/{vendor}/{partnerId}}.
     *
     * <p>{@code partnerId} trên path là node đã dán URL đó vào dashboard vendor, tức chủ
     * merchant. KHÔNG xét uỷ quyền: webhook báo tiền ĐÃ vào merchant đó, kể cả khi root
     * vừa gỡ quyền sau lúc tạo link — từ chối ở đây là làm mất giao dịch đã thu.</p>
     */
    public Resolved resolveForWebhook(Integer partnerId) {
        return toResolved(providerRepository.findByPartnerId(partnerId)
                .or(() -> resolveParentId(partnerId).flatMap(providerRepository::findByPartnerId))
                .orElseThrow(() -> new BusinessException("The center has not connected any tuition payment gateway.")), true);
    }

    private Resolved toResolved(PartnerPaymentProvider config) {
        return toResolved(config, false);
    }

    private Resolved toResolved(PartnerPaymentProvider config, boolean allowDisconnected) {
        if (!allowDisconnected && !"ACTIVE".equalsIgnoreCase(config.getStatus())) {
            throw new BusinessException(TuitionPaymentGateway.ERROR_GATEWAY_UNAVAILABLE,
                    "The tuition payment gateway is temporarily suspended.");
        }
        TuitionPaymentGateway gateway = gateways.get(config.getProvider());
        if (gateway == null) {
            throw new BusinessException("Vendor " + config.getProvider() + " is not supported yet.");
        }
        return new Resolved(gateway, buildCredentials(config), config.getPartnerId());
    }

    private Optional<Integer> resolveParentId(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .map(Partner::getParentId)
                .filter(java.util.Objects::nonNull);
    }

    /**
     * WHY merge clientId (plaintext, cột riêng) vào map giải mã từ credentials_enc?
     * -> Xem migration V20260816_02: client_id KHÔNG nằm trong blob mã hoá
     *    (không nhạy cảm bằng api-key/checksum-key). Gateway (PayOsGateway
     *    .buildClient) đọc CẢ 3 field từ 1 map duy nhất — resolver là nơi
     *    ghép lại, gateway không cần biết field nào mã hoá field nào không.
     *
     * WHY tên key của clientId phụ thuộc provider?
     * -> Cột {@code client_id} giữ "định danh merchant công khai", nhưng mỗi vendor
     *    gọi nó một tên: PayOS là {@code clientId}, VNPAY là {@code tmnCode}. Nếu
     *    đổ chung một key thì gateway VNPAY sẽ không tìm thấy tmnCode và báo "thiếu
     *    cấu hình" dù center đã lưu đầy đủ.
     */
    private Map<String, String> buildCredentials(PartnerPaymentProvider config) {
        Map<String, String> merged = new HashMap<>(decryptSensitiveFields(config.getCredentialsEnc()));
        merged.put(publicIdKeyFor(config.getProvider()), config.getClientId());
        return merged;
    }

    private String publicIdKeyFor(TuitionPaymentProvider provider) {
        return switch (provider) {
            case VNPAY -> VnPayTuitionGateway.CredentialKeys.TMN_CODE;
            // Stripe: cột client_id giữ PUBLISHABLE key (pk_live_...) — định danh công
            // khai, an toàn để lộ, mirror đúng vai trò clientId của PayOS. Secret key
            // và webhook secret nằm trong blob mã hoá.
            case STRIPE -> StripeTuitionGateway.CredentialKeys.PUBLISHABLE_KEY;
            default -> PayOsGateway.CredentialKeys.CLIENT_ID;
        };
    }

    /**
     * Gateway theo enum, KHÔNG chạm DB và KHÔNG cần credential.
     *
     * <p><b>WHY cần đường này bên cạnh {@link #resolveFor}?</b> Lúc áp một giao dịch đã
     * verify vào đơn, service phải quy đổi {@code intent.amount} (đơn vị chính) sang con
     * số vendor để so khớp với số tiền vendor báo về — quy tắc quy đổi thuộc về gateway
     * (xem {@code TuitionPaymentGateway.toVendorAmount}). Dùng {@code resolveFor} ở đó
     * là sai hai lần: tốn một vòng đọc DB, và nếu center vừa đổi vendor thì nó trả về
     * gateway MỚI trong khi đơn cũ được tạo bởi vendor CŨ — so khớp số tiền bằng quy tắc
     * của vendor khác là đường thẳng tới "amount mismatch" oan. Ở đây tra đúng
     * {@code intent.provider} đã ghi trên chính đơn đó.</p>
     */
    public TuitionPaymentGateway gatewayFor(TuitionPaymentProvider provider) {
        TuitionPaymentGateway gateway = gateways.get(provider);
        if (gateway == null) {
            throw new BusinessException("Vendor " + provider + " is not supported yet.");
        }
        return gateway;
    }

    private Map<String, String> decryptSensitiveFields(String credentialsEnc) {
        try {
            String json = cipher.decrypt(credentialsEnc);
            return objectMapper.readValue(json, new TypeReference<Map<String, String>>() {});
        } catch (Exception ex) {
            log.error("Không giải mã được credential thanh toán học phí", ex);
            throw new IllegalStateException("Could not decrypt the tuition payment credentials", ex);
        }
    }
}
