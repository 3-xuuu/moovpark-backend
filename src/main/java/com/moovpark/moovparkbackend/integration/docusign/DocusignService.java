package com.moovpark.moovparkbackend.integration.docusign;

import com.fasterxml.jackson.databind.*;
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
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.InputStream;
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
        if (envelopeId == null || envelopeId.isBlank() || terminal(i.getDocusignStatus())) {
            envelopeId = createEnvelope(i, token, locale);
            i.setDocusignEnvelopeId(envelopeId); i.setDocusignStatus("sent"); i.setDocusignSentAt(LocalDateTime.now());
            i.setDocusignInvestorSignedAt(null); i.setDocusignCompletedAt(null); investmentRepository.save(i);
        }
        if (i.getDocusignInvestorSignedAt() != null || i.getDocusignCompletedAt() != null) return result(i, null);
        String url = createRecipientView(i, envelopeId, token);
        return result(i, url);
    }

    public byte[] download(Investment i) {
        requireConfigured();
        if (i.getDocusignEnvelopeId() == null) throw new IllegalStateException("DocuSign envelope has not been created");
        try {
            return http.get().uri(api("/envelopes/" + i.getDocusignEnvelopeId() + "/documents/combined"))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken()).retrieve().body(byte[].class);
        } catch (RuntimeException e) {
            // DocuSign từ chối hoặc không phản hồi: lỗi của dịch vụ ngoài, không phải lỗi nội bộ → 502, không phải 500.
            log.warn("Could not download DocuSign envelope {}: {}", i.getDocusignEnvelopeId(), e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "DocuSign document is not available");
        }
    }

    @Transactional
    public void webhook(String rawBody, String signature) {
        if (!verifyHmac(rawBody, signature)) throw new SecurityException("Invalid DocuSign webhook signature");
        JsonNode root;
        try { root = objectMapper.readTree(rawBody); } catch (Exception e) { throw new IllegalArgumentException("Invalid DocuSign webhook JSON", e); }
        String envelopeId = text(root, "/data/envelopeId", text(root, "/envelopeId", null));
        String event = text(root, "/event", "");
        String status = text(root, "/data/envelopeSummary/status", event.replace("envelope-", ""));
        if (envelopeId == null) throw new IllegalArgumentException("DocuSign envelopeId missing");
        Investment i = investmentRepository.findByDocusignEnvelopeId(envelopeId).orElse(null);
        if (i == null) { log.warn("Ignoring DocuSign event for unknown envelope {}", envelopeId); return; }
        i.setDocusignStatus(status.toLowerCase(Locale.ROOT));
        if ("completed".equalsIgnoreCase(status) || "envelope-completed".equalsIgnoreCase(event)) complete(i);
        investmentRepository.save(i);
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

    private String createEnvelope(Investment i, String token, String locale) {
        // DocuSign can treat two recipient records that use the same mailbox as the
        // same signing person. In that case the embedded investor session can expose
        // both SignHere tabs and let the investor sign the Licensor block as well.
        // Two-party execution must always use two distinct recipient identities.
        if (i.getEmail().trim().equalsIgnoreCase(moovparkSignerEmail.trim())) {
            throw new IllegalStateException("Investor and MoovPark signer must use different email addresses");
        }

        ContractTemplate template = contractTemplate(i, locale);
        byte[] pdf;
        try (InputStream in = getClass().getResourceAsStream(template.resourcePath())) {
            if (in == null) throw new IllegalStateException("Contract template missing"); pdf = in.readAllBytes();
        } catch (Exception e) { throw new IllegalStateException("Cannot load contract template", e); }

        String investorName = firstNonBlank(i.getLegalRepresentative(), i.getFullName());
        String investorTitle = "vi".equalsIgnoreCase(template.language())
                ? "Đại diện pháp luật"
                : "Authorized Representative";
        Map<String, Object> investor = signer("1", "1", investorName, i.getEmail(),
                "investment-" + i.getId(), template.investorY(), investorTitle, true);
        Map<String, Object> moovpark = signer("2", "2", moovparkSignerName, moovparkSignerEmail,
                null, template.licensorY(), null, false);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("emailSubject", "MoovPark agreement for signature");
        body.put("documents", List.of(Map.of("documentBase64", Base64.getEncoder().encodeToString(pdf), "name", "MoovPark Agreement", "fileExtension", "pdf", "documentId", "1")));
        body.put("recipients", Map.of("signers", List.of(investor, moovpark)));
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

    private Map<String, Object> signer(String recipientId, String order, String name, String email,
                                       String clientUserId, int yPosition, String title, boolean includeIdentityTabs) {
        Map<String, Object> signer = new LinkedHashMap<>();
        signer.put("recipientId", recipientId); signer.put("routingOrder", order); signer.put("name", name); signer.put("email", email);
        if (clientUserId != null) signer.put("clientUserId", clientUserId);
        // Each recipient owns exactly one tab at a fixed position on the signature
        // page. Text anchors are intentionally avoided because repeated/partially
        // extracted PDF text can make DocuSign place a recipient's tab twice.
        Map<String, Object> tabs = new LinkedHashMap<>();
        tabs.put("signHereTabs", List.of(Map.of(
                "documentId", "1",
                "pageNumber", "3",
                "xPosition", "120",
                "yPosition", String.valueOf(yPosition),
                "scaleValue", "0.5")));
        if (includeIdentityTabs) {
            Map<String, Object> nameTab = editableTextTab(yPosition + 11, "Investor full name", name);
            Map<String, Object> titleTab = editableTextTab(yPosition + 31, "Investor title", title);
            tabs.put("textTabs", List.of(nameTab, titleTab));
        }
        Map<String, Object> dateTab = new LinkedHashMap<>(positionedTab(yPosition + 49));
        dateTab.put("dateFormat", "dd/MM/yyyy");
        tabs.put("dateSignedTabs", List.of(dateTab));
        signer.put("tabs", tabs);
        return signer;
    }

    private Map<String, Object> editableTextTab(int yPosition, String label, String value) {
        Map<String, Object> textTab = new LinkedHashMap<>(positionedTab(yPosition));
        textTab.put("tabLabel", label);
        textTab.put("value", value);
        textTab.put("required", "true");
        textTab.put("locked", "false");
        textTab.put("width", "150");
        return textTab;
    }

    private Map<String, Object> positionedTab(int yPosition) {
        return Map.of(
                "documentId", "1",
                "pageNumber", "3",
                "xPosition", "120",
                "yPosition", String.valueOf(yPosition),
                "font", "Arial",
                "fontSize", "Size8");
    }

    private ContractTemplate contractTemplate(Investment i, String requestedLocale) {
        String locale = requestedLocale == null ? "" : requestedLocale.trim();
        boolean vietnamese = "vi".equalsIgnoreCase(locale)
                || (locale.isBlank() && "VN".equalsIgnoreCase(i.getCountry()));
        boolean franchise = "MOOVOS_FRANCHISE".equalsIgnoreCase(i.getProductLine());

        String language = vietnamese ? "vi" : "en";
        String family = franchise ? "franchise" : "licensing";
        String path = "/documents/" + family + "_agreement_" + language + ".pdf";

        if (vietnamese) {
            return franchise
                    ? new ContractTemplate(path, language, 112, 202)
                    : new ContractTemplate(path, language, 112, 232);
        }
        return franchise
                ? new ContractTemplate(path, language, 157, 247)
                : new ContractTemplate(path, language, 67, 172);
    }

    private record ContractTemplate(String resourcePath, String language, int licensorY, int investorY) {}

    private Status result(Investment i, String signingUrl) {
        return new Status(enabled, configured(), i.getDocusignEnvelopeId(), i.getDocusignStatus(), signingUrl,
                i.getDocusignSentAt(), i.getDocusignInvestorSignedAt(), i.getDocusignCompletedAt());
    }

    private void syncEnvelope(Investment i, String token) {
        String envelopeId = i.getDocusignEnvelopeId();
        JsonNode envelope = http.get().uri(api("/envelopes/" + envelopeId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token).retrieve().body(JsonNode.class);
        String envelopeStatus = envelope == null ? null : envelope.path("status").asText(null);
        if (envelopeStatus != null && !envelopeStatus.isBlank()) i.setDocusignStatus(envelopeStatus.toLowerCase(Locale.ROOT));

        JsonNode recipients = http.get().uri(api("/envelopes/" + envelopeId + "/recipients"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token).retrieve().body(JsonNode.class);
        if (recipients != null) {
            for (JsonNode signer : recipients.path("signers")) {
                if ("1".equals(signer.path("recipientId").asText())
                        && "completed".equalsIgnoreCase(signer.path("status").asText())) {
                    LocalDateTime signedAt = parseDocusignDateTime(signer.path("signedDateTime").asText(null));
                    if (i.getDocusignInvestorSignedAt() == null) {
                        i.setDocusignInvestorSignedAt(signedAt != null ? signedAt : LocalDateTime.now());
                    }
                    break;
                }
            }
        }
        if ("completed".equalsIgnoreCase(envelopeStatus)) complete(i);
        investmentRepository.save(i);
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
        Map<String, Object> body = Map.of("returnUrl", returnUrl, "authenticationMethod", "none", "email", i.getEmail(),
                "userName", firstNonBlank(i.getLegalRepresentative(), i.getFullName()),
                "clientUserId", "investment-" + i.getId());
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
