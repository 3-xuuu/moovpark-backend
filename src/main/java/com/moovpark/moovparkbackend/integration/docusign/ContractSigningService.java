package com.moovpark.moovparkbackend.integration.docusign;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.models.ContractSigning;
import com.moovpark.moovparkbackend.repositories.ContractSigningRepository;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import com.moovpark.moovparkbackend.services.signing.SignedDocumentService;
import com.moovpark.moovparkbackend.services.signing.WebSigningService;
import org.springframework.beans.factory.annotation.Value;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Lượt ký hợp đồng Affiliate và thoả thuận Master, ký trên web ({@link WebSigningService}) hoặc qua DocuSign theo
 * {@code app.signing.agreements}; hợp đồng nhà đầu tư ở {@link DocusignService}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ContractSigningService {

    /** Khoá chỉ là ngày lập: mở lại hôm sau không coi là đổi nội dung. */
    public static final String DOC_DATE = "docDate";

    private final ContractSigningRepository signings;
    private final SignedDocumentService signedDocuments;
    private final DocusignService docusign;
    private final ContractTermsService contractTerms;
    private final ObjectMapper objectMapper;
    private final WebSigningService webSigning;

    @Value("${app.signing.agreements:web}")
    private String method = "web";

    public record View(Long subjectId, boolean configured, String status, LocalDateTime sentAt,
                       LocalDateTime signerSignedAt, LocalDateTime completedAt, boolean hasDocument, String signingUrl, String language,
                       String method, String ref) {}

    public record Signer(String name, String email) {}

    /** Trạng thái hiện tại; phong bì đang chờ ký thì hỏi lại DocuSign. */
    public View status(ContractKind kind, long subjectId) {
        ContractSigning s = latest(kind, subjectId);
        if (s != null && s.isOpen() && onDocuSign(s)) {
            try {
                sync(s);
            } catch (RuntimeException e) {
                log.warn("Could not refresh DocuSign envelope {}: {}", s.getEnvelopeId(), e.getMessage());
            }
        }
        return view(kind, subjectId, s, null);
    }

    /** Trạng thái đã biết của mọi hồ sơ cùng loại, không gọi DocuSign (cho danh sách của admin). */
    public List<View> known(ContractKind kind) {
        Map<Long, ContractSigning> last = new HashMap<>();
        signings.findAllByKindOrderByIdAsc(kind).forEach(s -> last.put(s.getSubjectId(), s));
        return last.values().stream().map(s -> view(kind, s.getSubjectId(), s, null)).toList();
    }

    /**
     * Gửi ký, hoặc dùng lại phong bì đang chờ nếu nội dung không đổi; đổi nội dung thì huỷ phong bì cũ.
     *
     * @param renewalKeys đã ký xong mà một trong các trường này đổi thì được ký bản mới (gia hạn)
     * @param returnUrl   khác null: ký ngay trên web và trả link ký; null: DocuSign gửi email mời ký
     */
    public View send(ContractKind kind, long subjectId, ContractTermsService.Terms terms, Signer signer,
                     Set<String> renewalKeys, String subject, String returnUrl) {
        if (!web() && !docusign.isConfigured()) {
            throw new BusinessException("SIGNING_UNAVAILABLE", "Electronic signing is not set up yet.");
        }
        try {
            return dispatch(kind, subjectId, terms, signer, renewalKeys, subject, returnUrl);
        } catch (RestClientException e) {
            log.warn("DocuSign failed for {} {}: {}", kind, subjectId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "DocuSign is not available");
        }
    }

    private View dispatch(ContractKind kind, long subjectId, ContractTermsService.Terms terms, Signer signer,
                          Set<String> renewalKeys, String subject, String returnUrl) {
        ContractSigning s = latest(kind, subjectId);
        if (s != null && s.isOpen() && onDocuSign(s)) sync(s);
        if (s != null && s.isCompleted()) {
            Map<String, String> signed = read(s).values();
            if (renewalKeys.stream().allMatch(k -> Objects.equals(signed.get(k), terms.values().get(k)))) {
                return view(kind, subjectId, s, null);
            }
        }
        if (s != null && s.isOpen() && !same(s, terms, signer)) {
            if (s.getSignerSignedAt() == null || (returnUrl == null && s.isWeb())) {
                // Ký trên web thì người gửi chính là MoovPark, gửi bản mới đồng nghĩa bỏ bản khách đã ký.
                if (onDocuSign(s)) docusign.voidOpenEnvelope(s.getEnvelopeId());
                s.setStatus(ContractSigning.VOIDED);
                persist(s);
            } else if (returnUrl == null) {
                // Không tự huỷ chữ ký đã có: người ký của MoovPark từ chối trên DocuSign rồi mới gửi bản mới được.
                throw new BusinessException("SIGNING_ALREADY_SIGNED", "The partner has already signed the previous version. "
                        + "Decline it in DocuSign as the MoovPark signer, then send again.");
            }
        }
        boolean created = s == null || !s.isOpen();
        // Đã ký rồi mà nội dung không đổi: không có gì để gửi, đừng báo là đã gửi.
        if (!created && returnUrl == null && s.isWeb() && s.getSignerSignedAt() != null) {
            throw new BusinessException("SIGNING_ALREADY_SIGNED",
                    "The partner has already signed this version. Countersign it or send it back.");
        }
        if (created) s = create(kind, subjectId, terms, signer, subject, returnUrl != null, s);
        if (s.isWeb()) {
            if (returnUrl == null && s.getSignerSignedAt() == null) webSigning.invite(s);
            return view(kind, subjectId, s, null);
        }
        if (returnUrl == null) {
            // Ký qua email: bấm gửi lại thì DocuSign gửi lại thư mời cho người đang tới lượt.
            if (!created) docusign.resend(s.getEnvelopeId());
            return view(kind, subjectId, s, null);
        }
        // Khách đã ký, đang chờ MoovPark: không còn gì để khách mở.
        if (s.getSignerSignedAt() != null) return view(kind, subjectId, s, null);
        String url = docusign.recipientView(s.getEnvelopeId(), s.getSignerName(), s.getSignerEmail(),
                clientUserId(kind, subjectId), returnUrl);
        return view(kind, subjectId, s, url);
    }

    /** Huỷ phong bì còn chờ ký (hồ sơ đã chấm dứt). Lỗi DocuSign chỉ ghi log. */
    public void cancel(ContractKind kind, long subjectId) {
        ContractSigning s = latest(kind, subjectId);
        if (s == null || !s.isOpen() || (!s.isWeb() && !docusign.isConfigured())) return;
        try {
            if (!s.isWeb()) docusign.voidOpenEnvelope(s.getEnvelopeId());
            s.setStatus(ContractSigning.VOIDED);
            persist(s);
        } catch (RuntimeException e) {
            log.warn("Could not void DocuSign envelope {}: {}", s.getEnvelopeId(), e.getMessage());
        }
    }

    /** Sự kiện webhook của phong bì không thuộc hợp đồng nhà đầu tư. */
    public void applyEvent(DocusignService.ForeignEvent event) {
        ContractSigning s = signings.findByEnvelopeId(event.envelopeId()).orElse(null);
        if (s == null) {
            log.warn("Ignoring DocuSign event for unknown envelope {}", event.envelopeId());
            return;
        }
        apply(s, event.status(), null);
    }

    /** Bản đã ký mới nhất. Phong bì của năm mới chưa xong thì vẫn trả bản đã ký trước đó. */
    public byte[] download(ContractKind kind, long subjectId) {
        ContractSigning s = latest(kind, subjectId);
        if (s != null && s.isCompleted()) return signedDocuments.envelopeCopy(kind, subjectId, s.getEnvelopeId());
        return signedDocuments.latest(kind, subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("No signed document yet"));
    }

    private ContractSigning create(ContractKind kind, long subjectId, ContractTermsService.Terms terms, Signer signer,
                                   String subject, boolean embedded, ContractSigning previous) {
        String envelopeId;
        if (web()) {
            envelopeId = ContractSigning.WEB_PREFIX + UUID.randomUUID();
        } else {
            byte[] pdf = contractTerms.render(terms);
            envelopeId = docusign.sendEnvelope(pdf, contractTerms.signatureBlocks(pdf, terms.language()), subject,
                    signer.name(), signer.email(), embedded ? clientUserId(kind, subjectId) : null);
        }
        ContractSigning s = new ContractSigning();
        s.setKind(kind);
        s.setSubjectId(subjectId);
        s.setEnvelopeId(envelopeId);
        s.setStatus(ContractSigning.SENT);
        s.setSignerName(signer.name());
        s.setSignerEmail(signer.email());
        s.setTermsJson(write(terms));
        s.setSentAt(LocalDateTime.now());
        if (previous != null) {
            // Đổi nội dung không được xoá giới hạn gửi mã.
            s.setOtpSends(previous.getOtpSends());
            s.setOtpSentAt(previous.getOtpSentAt());
            s.setOtpWindowAt(previous.getOtpWindowAt());
        }
        try {
            return signings.save(s);
        } catch (DataIntegrityViolationException raced) {
            // Người khác vừa gửi cùng hồ sơ: huỷ phong bì thừa để không ai ký vào bản hệ thống không biết.
            if (!web()) docusign.voidOpenEnvelope(envelopeId);
            throw new BusinessException("SIGNING_IN_PROGRESS", "This agreement was just sent. Refresh and try again.");
        }
    }

    /** Huỷ lại các phong bì của thoả thuận Master đã chấm dứt mà lần huỷ trước không thành. */
    @Scheduled(initialDelayString = "${app.docusign.archive-initial-delay-ms:60000}",
            fixedDelayString = "${app.docusign.archive-delay-ms:300000}")
    public void voidEndedAgreements() {
        signings.findOpenOfEndedMasters().forEach(s -> cancel(s.getKind(), s.getSubjectId()));
    }

    public boolean signsOnWeb() {
        return web();
    }

    private boolean web() {
        return !"docusign".equalsIgnoreCase(method);
    }

    private boolean onDocuSign(ContractSigning s) {
        return !s.isWeb() && docusign.isConfigured();
    }

    private void sync(ContractSigning s) {
        DocusignService.EnvelopeState state = docusign.envelopeState(s.getEnvelopeId());
        apply(s, state.status(), state.signerSignedAt());
    }

    private void apply(ContractSigning s, String status, LocalDateTime signerSignedAt) {
        if (s.isCompleted() || status == null || status.isBlank()) return;
        s.setStatus(status.toLowerCase(Locale.ROOT));
        if (signerSignedAt != null && s.getSignerSignedAt() == null) s.setSignerSignedAt(signerSignedAt);
        if (ContractSigning.COMPLETED.equals(s.getStatus())) {
            LocalDateTime now = LocalDateTime.now();
            s.setCompletedAt(now);
            if (s.getSignerSignedAt() == null) s.setSignerSignedAt(now);
        }
        persist(s);
    }

    private void persist(ContractSigning s) {
        s.setVersion(signings.save(s).getVersion());
    }

    private boolean same(ContractSigning s, ContractTermsService.Terms terms, Signer signer) {
        ContractTermsService.Terms sent = read(s);
        return s.isWeb() == web() && sent.template().equals(terms.template()) && content(sent).equals(content(terms))
                && s.getSignerName().equals(signer.name()) && s.getSignerEmail().equalsIgnoreCase(signer.email());
    }

    private static Map<String, String> content(ContractTermsService.Terms terms) {
        Map<String, String> values = new HashMap<>(terms.values());
        values.remove(DOC_DATE);
        return values;
    }

    private ContractSigning latest(ContractKind kind, long subjectId) {
        return signings.findFirstByKindAndSubjectIdOrderByIdDesc(kind, subjectId).orElse(null);
    }

    private View view(ContractKind kind, long subjectId, ContractSigning s, String url) {
        boolean stored = (s != null && s.isCompleted()) || signedDocuments.exists(kind, subjectId);
        boolean configured = web() || docusign.isConfigured();
        String current = web() ? "web" : "docusign";
        if (s == null) return new View(subjectId, configured, null, null, null, null, stored, url, null, current, null);
        // Lượt còn mở hoặc đã ký xong thì đi theo nơi nó đang nằm: phong bì DocuSign cũ không ký được trên web và ngược lại.
        String rowMethod = !s.isOpen() && !s.isCompleted() ? current : s.isWeb() ? "web" : "docusign";
        return new View(subjectId, configured, s.getStatus(), s.getSentAt(), s.getSignerSignedAt(),
                s.getCompletedAt(), stored, url, read(s).language(), rowMethod, s.getEnvelopeId());
    }

    private static String clientUserId(ContractKind kind, long subjectId) {
        return kind.name().toLowerCase(Locale.ROOT) + "-" + subjectId;
    }

    private ContractTermsService.Terms read(ContractSigning s) {
        try {
            return objectMapper.readValue(s.getTermsJson(), ContractTermsService.Terms.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not read the contract terms", e);
        }
    }

    private String write(ContractTermsService.Terms terms) {
        try {
            return objectMapper.writeValueAsString(terms);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not store the contract terms", e);
        }
    }
}
