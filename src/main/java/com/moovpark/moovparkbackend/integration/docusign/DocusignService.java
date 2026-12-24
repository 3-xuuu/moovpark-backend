package com.moovpark.moovparkbackend.integration.docusign;

import com.fasterxml.jackson.databind.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.portal.*;
import io.jsonwebtoken.Jwts;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocusignService {
    @Value("${app.docusign.enabled:false}") private boolean enabled;
    @Value("${app.docusign.integration-key:}") private String integrationKey;
    @Value("${app.docusign.user-id:}") private String userId;
    @Value("${app.docusign.account-id:}") private String accountId;
    @Value("${app.docusign.private-key:}") private String privateKeyPem;
    @Value("${app.docusign.oauth-host:account-d.docusign.com}") private String oauthHost;
    @Value("${app.docusign.api-base-url:https://demo.docusign.net/restapi}") private String apiBaseUrl;
    @Value("${app.docusign.portal-return-url:https://portal.moovpark.com/dashboard?docusign=return}") private String returnUrl;
    @Value("${app.docusign.webhook-url:}") private String webhookUrl;
    @Value("${app.docusign.webhook-hmac-secret:}") private String webhookHmacSecret;
    @Value("${app.docusign.moovpark-signer-name:}") private String moovparkSignerName;
    @Value("${app.docusign.moovpark-signer-email:}") private String moovparkSignerEmail;

    private final InvestmentRepository investmentRepository;
    private final InvestmentDocumentAcceptanceRepository acceptanceRepository;
    private final InvestmentJourneyRepository journeyRepository;
    private final ApplicationEventPublisherFacade events;
    private final ObjectMapper objectMapper;
    private final ContractTermsService contractTerms;
    private RestClient http;

    public record Status(boolean enabled, boolean configured, String envelopeId, String status, String signingUrl,
                         LocalDateTime sentAt, LocalDateTime investorSignedAt, LocalDateTime completedAt) {}

    @PostConstruct
    void init() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(10)); f.setReadTimeout(Duration.ofSeconds(30));
        http = RestClient.builder().requestFactory(f).build();
        if (enabled && !configured()) log.warn("DocuSign enabled but required credentials are missing");
    }

    @Transactional
    public Status status(Investment i) {
        if (configured() && i.getDocusignEnvelopeId() != null && !i.getDocusignEnvelopeId().isBlank()) {
            try {
                syncEnvelope(i, accessToken());
            } catch (RuntimeException e) {
                log.warn("Could not refresh DocuSign envelope {}: {}", i.getDocusignEnvelopeId(), e.getMessage());
            }
        }
        return result(i, null);
    }

    @Transactional
    public Status start(Investment i, String locale) {
        requireConfigured();
        String token = accessToken();
        String envelopeId = i.getDocusignEnvelopeId();
        if (envelopeId != null && !envelopeId.isBlank()) syncEnvelope(i, token);
        boolean live = ContractTermsService.envelopeOpen(i);
        // Khách đã ký nhưng phong bì bị từ chối hoặc huỷ thì chữ ký đó không còn giá trị: phải ký lại được.
        if (i.getDocusignCompletedAt() != null || (live && i.getDocusignInvestorSignedAt() != null)) return result(i, null);
        // Phong bì chưa ai ký mà không có nội dung đã chốt: tạo từ bản mẫu còn chỗ trống, hoặc khách vừa sửa địa chỉ.
        boolean outdated = live && i.getContractTerms() == null;
        if (!live || outdated) {
            ContractTermsService.Terms terms = contractTerms.freeze(i, locale);
            String previous = outdated ? envelopeId : null;
            envelopeId = createEnvelope(i, token, terms);
            i.setDocusignEnvelopeId(envelopeId); i.setDocusignStatus("sent"); i.setDocusignSentAt(LocalDateTime.now());
            i.setDocusignInvestorSignedAt(null); i.setDocusignCompletedAt(null); investmentRepository.save(i);
            if (previous != null) voidEnvelope(previous, token);
        }
        String url = createRecipientView(i, envelopeId, token);
        return result(i, url);
    }

    /**
     * Thu hồi phong bì chưa ký trước khi nội dung hợp đồng đổi, để trang ký còn mở ở tab khác không ký được bản cũ.
     * Đã ký thì từ chối; không huỷ được thì báo lỗi, và người gọi không được lưu thay đổi.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public void withdraw(Investment i) {
        if (!configured() || !ContractTermsService.envelopeOpen(i)) return;
        try {
            String token = accessToken();
            syncEnvelope(i, token);
            if (i.getDocusignInvestorSignedAt() == null && i.getDocusignCompletedAt() == null
                    && ContractTermsService.envelopeOpen(i)) {
                requestVoid(i.getDocusignEnvelopeId(), token);
            }
        } catch (RestClientException e) {
            log.warn("Could not withdraw DocuSign envelope {}: {}", i.getDocusignEnvelopeId(), e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "DocuSign is not available");
        }
        if (i.getDocusignInvestorSignedAt() != null || i.getDocusignCompletedAt() != null) {
            throw new BusinessException("The contract is already signed");
        }
        i.setDocusignEnvelopeId(null); i.setDocusignStatus(null); i.setDocusignSentAt(null);
    }

    public byte[] download(Investment i) {
        requireConfigured();
        if (i.getDocusignEnvelopeId() == null) throw new IllegalStateException("DocuSign envelope has not been created");
        return combinedPdf(i.getDocusignEnvelopeId());
    }

    public byte[] combinedPdf(String envelopeId) {
        requireConfigured();
        try {
            return http.get().uri(api("/envelopes/" + envelopeId + "/documents/combined"))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken()).retrieve().body(byte[].class);
        } catch (RuntimeException e) {
            // DocuSign từ chối hoặc không phản hồi: lỗi của dịch vụ ngoài, không phải lỗi nội bộ → 502, không phải 500.
            log.warn("Could not download DocuSign envelope {}: {}", envelopeId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "DocuSign document is not available");
        }
    }

    public boolean isConfigured() {
        return configured();
    }

    /** Gửi lại thư mời ký cho người đang tới lượt. */
    public void resend(String envelopeId) {
        requireConfigured();
        http.put().uri(api("/envelopes/" + envelopeId + "?resend_envelope=true")).contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken()).body(Map.of())
                .retrieve().toBodilessEntity();
    }

    /** Huỷ một phong bì chưa ký xong; lỗi từ DocuSign được ném cho người gọi. */
    public void voidOpenEnvelope(String envelopeId) {
        requireConfigured();
        requestVoid(envelopeId, accessToken());
    }

    /** Sự kiện của một phong bì không thuộc hợp đồng nhà đầu tư (Affiliate, Master). */
    public record ForeignEvent(String envelopeId, String status) {}

    @Transactional
    public Optional<ForeignEvent> webhook(String rawBody, String signature) {
        if (!verifyHmac(rawBody, signature)) throw new SecurityException("Invalid DocuSign webhook signature");
        JsonNode root;
        try { root = objectMapper.readTree(rawBody); } catch (Exception e) { throw new IllegalArgumentException("Invalid DocuSign webhook JSON", e); }
        String envelopeId = text(root, "/data/envelopeId", text(root, "/envelopeId", null));
        String event = text(root, "/event", "");
        String status = text(root, "/data/envelopeSummary/status", event.replace("envelope-", ""));
        if (envelopeId == null) throw new IllegalArgumentException("DocuSign envelopeId missing");
        Investment i = investmentRepository.findByDocusignEnvelopeId(envelopeId).orElse(null);
        boolean completed = "completed".equalsIgnoreCase(status) || "envelope-completed".equalsIgnoreCase(event);
        if (i == null) return Optional.of(new ForeignEvent(envelopeId, completed ? "completed" : status));
        applyStatus(i, status);
        if (completed) complete(i);
        investmentRepository.save(i);
        return Optional.empty();
    }

    /** Phong bì bị từ chối hoặc huỷ: chữ ký và nội dung đã chốt của nó hết hiệu lực. */
    private void applyStatus(Investment i, String status) {
        boolean closing = terminal(status) && !terminal(i.getDocusignStatus());
        i.setDocusignStatus(status.toLowerCase(Locale.ROOT));
        if (closing && i.getDocusignCompletedAt() == null) {
            i.setDocusignInvestorSignedAt(null);
            i.setContractTerms(null);
        }
    }

    private void complete(Investment i) {
        boolean firstCompletion = i.getDocusignCompletedAt() == null;
        LocalDateTime now = firstCompletion ? LocalDateTime.now() : i.getDocusignCompletedAt();
        if (i.getDocusignInvestorSignedAt() == null) i.setDocusignInvestorSignedAt(now);
        if (firstCompletion) i.setDocusignCompletedAt(now);
        // Recipient #2 is the authorised MoovPark signer. A completed envelope
        // therefore is also the authoritative MoovPark countersign milestone.
        if (i.getCountersignedAt() == null) i.setCountersignedAt(now);
        if (!firstCompletion) return; // idempotent Connect/status retries
        InvestmentDocumentAcceptance a = acceptanceRepository
                .findByInvestmentIdAndDocumentCodeIgnoreCase(i.getId(), "CONTRACT").orElseGet(InvestmentDocumentAcceptance::new);
        a.setInvestmentId(i.getId()); a.setDocumentCode("CONTRACT"); a.setViewed(true); a.setAccepted(true);
        a.setAcceptedAt(now); acceptanceRepository.save(a);
        if (i.getCurrentStage() < 5) i.setCurrentStage(5);
        journeyRepository.findByInvestmentId(i.getId()).ifPresent(j -> { if (j.getCurrentStage() < 5) { j.setCurrentStage(5); journeyRepository.save(j); } });
        events.publish(i.getId(), PortalNotificationType.CONTRACT_SIGNED);
    }

    /** Huỷ phong bì cũ để không ai ký nhầm. Lỗi ở đây không chặn việc ký: khách chỉ nhận được link của phong bì mới. */
    private void voidEnvelope(String envelopeId, String token) {
        try {
            requestVoid(envelopeId, token);
        } catch (RuntimeException e) {
            log.warn("Could not void replaced DocuSign envelope {}: {}", envelopeId, e.getMessage());
        }
    }

    private void requestVoid(String envelopeId, String token) {
        http.put().uri(api("/envelopes/" + envelopeId)).contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .body(Map.of("status", "voided", "voidedReason", "Replaced by an updated agreement"))
                .retrieve().toBodilessEntity();
    }

    private String createEnvelope(Investment i, String token, ContractTermsService.Terms terms) {
        // DocuSign can treat two recipient records that use the same mailbox as the
        // same signing person. In that case the embedded investor session can expose
        // both SignHere tabs and let the investor sign the Licensor block as well.
        // Two-party execution must always use two distinct recipient identities.
        requireSeparateMailbox(i.getEmail());

        byte[] pdf = contractTerms.render(terms);
        List<ContractTermsService.SignatureBlock> blocks = contractTerms.signatureBlocks(pdf, terms.language());

        String investorName = firstNonBlank(i.getLegalRepresentative(), i.getFullName());
        Map<String, Object> investor = signer("1", "1", investorName, i.getEmail(),
                "investment-" + i.getId(), blocks.get(1), terms.values().get("representativeTitle"));
        return postEnvelope(pdf, "MoovPark agreement for signature", investor, moovparkSigner(blocks.get(0)), token);
    }

    /**
     * Gửi một phong bì hai bên ký cho hợp đồng ngoài Portal nhà đầu tư.
     *
     * @param clientUserId khác null thì ký ngay trên web; null thì DocuSign gửi email mời ký.
     */
    public String sendEnvelope(byte[] pdf, List<ContractTermsService.SignatureBlock> blocks, String subject,
                        String name, String email, String clientUserId) {
        requireConfigured();
        requireSeparateMailbox(email);
        Map<String, Object> counterparty = signer("1", "1", name, email, clientUserId, blocks.get(1), null);
        return postEnvelope(pdf, subject, counterparty, moovparkSigner(blocks.get(0)), accessToken());
    }

    private Map<String, Object> moovparkSigner(ContractTermsService.SignatureBlock block) {
        return signer("2", "2", moovparkSignerName, moovparkSignerEmail, null, block, null);
    }

    private void requireSeparateMailbox(String email) {
        if (email.trim().equalsIgnoreCase(moovparkSignerEmail.trim())) {
            throw new IllegalStateException("Investor and MoovPark signer must use different email addresses");
        }
    }

    private String postEnvelope(byte[] pdf, String subject, Map<String, Object> first, Map<String, Object> moovpark,
                                String token) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("emailSubject", subject);
        body.put("documents", List.of(Map.of("documentBase64", Base64.getEncoder().encodeToString(pdf), "name", "MoovPark Agreement", "fileExtension", "pdf", "documentId", "1")));
        body.put("recipients", Map.of("signers", List.of(first, moovpark)));
        body.put("status", "sent");
        if (!webhookUrl.isBlank()) body.put("eventNotification", Map.of(
                "url", webhookUrl,
                "loggingEnabled", "true",
                "requireAcknowledgment", "true",
                "deliveryMode", "SIM",
                "includeHMAC", "true",
                "events", List.of("envelope-sent", "envelope-declined", "envelope-voided", "envelope-completed"),
                "eventData", Map.of("version", "restv2.1", "format", "json", "includeData", List.of())));
        JsonNode response = http.post().uri(api("/envelopes")).contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token).body(body).retrieve().body(JsonNode.class);
        String id = response == null ? null : response.path("envelopeId").asText(null);
        if (id == null) throw new IllegalStateException("DocuSign did not return envelopeId"); return id;
    }

    /** @param title chức vụ để điền sẵn; null với MoovPark vì mẫu đã in sẵn tên và chức vụ người ký. */
    private Map<String, Object> signer(String recipientId, String order, String name, String email,
                                       String clientUserId, ContractTermsService.SignatureBlock block, String title) {
        Map<String, Object> signer = new LinkedHashMap<>();
        signer.put("recipientId", recipientId); signer.put("routingOrder", order); signer.put("name", name); signer.put("email", email);
        if (clientUserId != null) signer.put("clientUserId", clientUserId);
        // Mỗi người ký có đúng một ô ở toạ độ đo từ chính file gửi đi. Không dùng text anchor của DocuSign:
        // nhãn "Chữ ký:" lặp lại hai lần nên một người có thể nhận cả hai ô.
        Map<String, Object> tabs = new LinkedHashMap<>();
        Map<String, Object> signHere = new LinkedHashMap<>(positionedTab(block.signature(), 20));
        signHere.put("scaleValue", "0.5");
        tabs.put("signHereTabs", List.of(signHere));
        if (title != null) {
            tabs.put("textTabs", List.of(editableTextTab(block.name(), "Investor full name", name),
                    editableTextTab(block.title(), "Investor title", title)));
        }
        Map<String, Object> dateTab = new LinkedHashMap<>(positionedTab(block.date(), 9));
        dateTab.put("dateFormat", "dd/MM/yyyy"); dateTab.put("font", "Arial"); dateTab.put("fontSize", "Size8");
        tabs.put("dateSignedTabs", List.of(dateTab));
        signer.put("tabs", tabs);
        return signer;
    }

    private Map<String, Object> editableTextTab(ContractTermsService.Spot spot, String label, String value) {
        Map<String, Object> textTab = new LinkedHashMap<>(positionedTab(spot, 12));
        textTab.put("font", "Arial"); textTab.put("fontSize", "Size8");
        textTab.put("tabLabel", label);
        textTab.put("value", value);
        textTab.put("required", "true");
        textTab.put("locked", "false");
        textTab.put("width", "150");
        return textTab;
    }

    /** @param rise DocuSign tính toạ độ ở mép trên của ô, còn {@code spot} là chân chữ của nhãn. */
    private Map<String, Object> positionedTab(ContractTermsService.Spot spot, int rise) {
        return Map.of(
                "documentId", "1",
                "pageNumber", String.valueOf(spot.page()),
                "xPosition", String.valueOf(Math.round(spot.x()) + 4),
                "yPosition", String.valueOf(Math.round(spot.y()) - rise));
    }

    private Status result(Investment i, String signingUrl) {
        return new Status(enabled, configured(), i.getDocusignEnvelopeId(), i.getDocusignStatus(), signingUrl,
                i.getDocusignSentAt(), i.getDocusignInvestorSignedAt(), i.getDocusignCompletedAt());
    }

    private void syncEnvelope(Investment i, String token) {
        EnvelopeState state = envelopeState(i.getDocusignEnvelopeId(), token);
        // Đã ký xong thì giữ nguyên hồ sơ: bản đã ký là việc của người quản trị, không tự xoá.
        if (state.gone() && i.getDocusignCompletedAt() != null) return;
        if (state.status() != null) applyStatus(i, state.status());
        if (state.signerSignedAt() != null && i.getDocusignInvestorSignedAt() == null && !terminal(i.getDocusignStatus())) {
            i.setDocusignInvestorSignedAt(state.signerSignedAt());
        }
        if ("completed".equalsIgnoreCase(state.status())) complete(i);
        investmentRepository.save(i);
    }

    public record EnvelopeState(String status, LocalDateTime signerSignedAt, boolean gone) {}

    public EnvelopeState envelopeState(String envelopeId) {
        requireConfigured();
        return envelopeState(envelopeId, accessToken());
    }

    /** {@code signerSignedAt} là giờ ký của người ký thứ nhất (khách), null nếu chưa ký. */
    private EnvelopeState envelopeState(String envelopeId, String token) {
        JsonNode envelope;
        try {
            envelope = http.get().uri(api("/envelopes/" + envelopeId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token).retrieve().body(JsonNode.class);
        } catch (RestClientResponseException e) {
            if (!e.getResponseBodyAsString().contains("ENVELOPE_DOES_NOT_EXIST")) throw e;
            log.warn("DocuSign envelope {} does not exist in this account", envelopeId);
            return new EnvelopeState("voided", null, true);
        }
        String status = envelope == null ? null : envelope.path("status").asText(null);
        if (status != null && status.isBlank()) status = null;

        JsonNode recipients = http.get().uri(api("/envelopes/" + envelopeId + "/recipients"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token).retrieve().body(JsonNode.class);
        LocalDateTime signedAt = null;
        if (recipients != null) {
            for (JsonNode signer : recipients.path("signers")) {
                if ("1".equals(signer.path("recipientId").asText())
                        && "completed".equalsIgnoreCase(signer.path("status").asText())) {
                    signedAt = parseDocusignDateTime(signer.path("signedDateTime").asText(null));
                    if (signedAt == null) signedAt = LocalDateTime.now();
                    break;
                }
            }
        }
        return new EnvelopeState(status, signedAt, false);
    }

    private LocalDateTime parseDocusignDateTime(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        } catch (RuntimeException ignored) {
            try { return LocalDateTime.parse(value); } catch (RuntimeException invalid) { return null; }
        }
    }

    private String createRecipientView(Investment i, String envelopeId, String token) {
        return recipientView(envelopeId, firstNonBlank(i.getLegalRepresentative(), i.getFullName()), i.getEmail(),
                "investment-" + i.getId(), returnUrl, token);
    }

    public String recipientView(String envelopeId, String name, String email, String clientUserId, String backTo) {
        requireConfigured();
        return recipientView(envelopeId, name, email, clientUserId, backTo, accessToken());
    }

    private String recipientView(String envelopeId, String name, String email, String clientUserId, String backTo,
                                 String token) {
        Map<String, Object> body = Map.of("returnUrl", backTo, "authenticationMethod", "none", "email", email,
                "userName", name, "clientUserId", clientUserId);
        JsonNode response = http.post().uri(api("/envelopes/" + envelopeId + "/views/recipient"))
                .contentType(MediaType.APPLICATION_JSON).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .body(body).retrieve().body(JsonNode.class);
        String url = response == null ? null : response.path("url").asText(null);
        if (url == null) throw new IllegalStateException("DocuSign did not return signing URL"); return url;
    }

    private String accessToken() {
        Instant now = Instant.now();
        String assertion = Jwts.builder().issuer(integrationKey).subject(userId).audience().add(oauthHost).and()
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(300)))
                .claim("scope", "signature impersonation").signWith(privateKey(), Jwts.SIG.RS256).compact();
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer"); form.add("assertion", assertion);
        JsonNode response = http.post().uri("https://" + oauthHost + "/oauth/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
        String token = response == null ? null : response.path("access_token").asText(null);
        if (token == null) throw new IllegalStateException("DocuSign OAuth did not return access_token"); return token;
    }

    private PrivateKey privateKey() {
        try {
            String clean = privateKeyPem.replace("\\n", "\n").replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "").replaceAll("\\s", "");
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(clean)));
        } catch (Exception e) { throw new IllegalStateException("Invalid DocuSign PKCS#8 private key", e); }
    }

    private boolean verifyHmac(String body, String signature) {
        if (webhookHmacSecret.isBlank() || signature == null || signature.isBlank()) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(webhookHmacSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = Base64.getEncoder().encode(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected, signature.trim().getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    private boolean configured() { return enabled && notBlank(integrationKey, userId, accountId, privateKeyPem, moovparkSignerName, moovparkSignerEmail, webhookUrl, webhookHmacSecret); }
    private boolean notBlank(String... values) { return Arrays.stream(values).allMatch(v -> v != null && !v.isBlank()); }
    private String firstNonBlank(String preferred, String fallback) { return preferred != null && !preferred.isBlank() ? preferred.trim() : fallback; }
    private void requireConfigured() { if (!configured()) throw new IllegalStateException("DocuSign integration is not configured"); }
    private boolean terminal(String status) { return "declined".equalsIgnoreCase(status) || "voided".equalsIgnoreCase(status); }
    private String api(String path) { return apiBaseUrl.replaceAll("/$", "") + "/v2.1/accounts/" + accountId + path; }
    private String text(JsonNode root, String pointer, String fallback) { JsonNode n = root.at(pointer); return n.isMissingNode() || n.isNull() ? fallback : n.asText(fallback); }
}
