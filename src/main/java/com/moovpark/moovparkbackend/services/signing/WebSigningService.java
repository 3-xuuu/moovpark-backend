package com.moovpark.moovparkbackend.services.signing;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.assessment.SignatureInk;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.models.ContractSigning;
import com.moovpark.moovparkbackend.models.SignedDocument;
import com.moovpark.moovparkbackend.repositories.ContractSigningRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

/**
 * Ký ngay trên web, không qua DocuSign: khách vẽ chữ ký và xác nhận bằng mã gửi vào email đã ghi trong hồ sơ ký,
 * MoovPark ký đối ứng, rồi máy chủ dựng và giữ bản PDF. Đây là "hình thức xác nhận khác" theo thoả thuận của hai bên,
 * không phải chữ ký số, nên câu đồng ý nằm ngay trong văn bản.
 */
@Service
@RequiredArgsConstructor
public class WebSigningService {

    static final int MAX_ATTEMPTS = 5;
    private static final int TTL_MINUTES = 10;
    private static final int COOLDOWN_SECONDS = 60;
    static final int MAX_CODES_PER_DAY = 10;
    private static final SecureRandom RNG = new SecureRandom();
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ContractSigningRepository signings;
    private final SignedDocumentService signedDocuments;
    private final ContractTermsService contractTerms;
    private final EmailService email;
    private final ObjectMapper objectMapper;

    @Value("${app.portal.url:https://portal.moovpark.com}")
    private String portalUrl;

    @Value("${app.portal.admin-notification-email:contact@moovpark.com}")
    private String adminEmail;

    /** Bản để đọc trước khi ký; khách đã ký thì có chữ ký của khách. */
    public byte[] preview(ContractKind kind, long subjectId, String ref) {
        ContractSigning s = open(kind, subjectId, ref);
        ContractTermsService.Terms terms = terms(s);
        return contractTerms.renderSigned(terms, blank(), customer(s), note(s, terms, null));
    }

    public void sendCode(ContractKind kind, long subjectId, String ref) {
        ContractSigning s = awaitingSigner(kind, subjectId, ref);
        LocalDateTime now = LocalDateTime.now();
        if (s.getOtpSentAt() != null && s.getOtpSentAt().isAfter(now.minusSeconds(COOLDOWN_SECONDS))) {
            throw new BusinessException("SIGNING_CODE_TOO_SOON", "Please wait a minute before requesting another code.");
        }
        if (s.getOtpWindowAt() == null || s.getOtpWindowAt().isBefore(now.minusDays(1))) {
            s.setOtpWindowAt(now);
            s.setOtpSends(0);
        }
        if (s.getOtpSends() >= MAX_CODES_PER_DAY) {
            throw new BusinessException("SIGNING_CODE_LIMIT", "Too many codes were requested. Try again tomorrow.");
        }
        s.setOtpSends(s.getOtpSends() + 1);
        String code = String.format("%06d", RNG.nextInt(1_000_000));
        s.setOtpHash(hash(s, code));
        s.setOtpSentAt(now);
        signings.save(s);
        signings.resetOtpAttempts(s.getId());
        boolean vi = vi(s);
        mail(s.getSignerEmail(), vi ? "Mã xác nhận ký hợp đồng" : "Your agreement signing code",
                EmailLayout.p(vi ? "Nhập mã này để ký hợp đồng với MoovPark:" : "Enter this code to sign your MoovPark agreement:")
                        + EmailLayout.callout("<strong style=\"font-size:28px;letter-spacing:6px\">" + code + "</strong>")
                        + EmailLayout.small(vi ? "Mã hết hạn sau " + TTL_MINUTES + " phút. Không gửi mã cho người khác."
                        : "The code expires in " + TTL_MINUTES + " minutes. Do not share it."));
    }

    public void sign(ContractKind kind, long subjectId, String ref, String code, SignatureInk ink, String ip, String agent) {
        ContractSigning s = awaitingSigner(kind, subjectId, ref);
        String image = ink.toPngDataUri();
        if (s.getOtpHash() == null || s.getOtpSentAt().isBefore(LocalDateTime.now().minusMinutes(TTL_MINUTES))) {
            throw new BusinessException("SIGNING_CODE_EXPIRED", "The code has expired. Request a new one.");
        }
        if (signings.countOtpAttempt(s.getId(), MAX_ATTEMPTS) == 0) {
            throw new BusinessException("SIGNING_CODE_LOCKED", "Too many attempts. Request a new code.");
        }
        if (!MessageDigest.isEqual(s.getOtpHash().getBytes(StandardCharsets.US_ASCII),
                hash(s, code).getBytes(StandardCharsets.US_ASCII))) {
            throw new BusinessException("SIGNING_CODE_WRONG", "The code is not correct.");
        }
        s.setOtpHash(null);
        s.setBodySha256(sha256(contractTerms.text(terms(s))));
        s.setSignatureImage(image);
        s.setSignerSignedAt(LocalDateTime.now());
        s.setSignerIp(cut(ip, 128));
        s.setSignerAgent(cut(agent, 255));
        signings.save(s);
        mail(adminEmail, "Agreement waiting for MoovPark signature",
                EmailLayout.p(esc(s.getSignerName()) + " signed (" + kind + " #" + subjectId + "). "
                        + "Countersign it in the MoovPark admin."));
    }

    /** MoovPark ký đối ứng: dựng bản hai chữ ký, lưu lại và gửi cho khách. */
    @Transactional
    public void countersign(ContractKind kind, long subjectId, String ref, SignatureInk ink, String adminName) {
        ContractSigning s = signedByPartner(kind, subjectId, ref);
        LocalDateTime now = LocalDateTime.now();
        ContractTermsService.Terms terms = terms(s);
        if (!sha256(contractTerms.text(terms)).equals(s.getBodySha256())) {
            throw new BusinessException("SIGNING_TEMPLATE_CHANGED",
                    "The agreement wording changed after the partner signed. Send it back so they sign the new wording.");
        }
        var licensor = new ContractTermsService.Mark(ink.toPngDataUri(), local(now).format(DAY), null, null);
        String countersigned = (vi(s) ? " Bên A ký lúc " : " Party A signed at ") + local(now).format(MOMENT)
                + " (UTC+7).";
        byte[] pdf = contractTerms.renderSigned(terms, licensor, customer(s), note(s, terms, countersigned));
        s.setStatus(ContractSigning.COMPLETED);
        s.setCompletedAt(now);
        s.setCountersignedBy(cut(adminName, 255));
        // Ghi ngay để dòng đã bị người khác sửa thì dừng ở đây, trước khi có bản PDF hay thư nào.
        signings.saveAndFlush(s);
        signedDocuments.store(kind, subjectId, SignedDocument.DRAWN, s.getEnvelopeId(), pdf);
        email.sendEmailWithPdfAttachment(s.getSignerEmail(), vi(s) ? "Hợp đồng đã ký đủ hai bên" : "Your signed agreement",
                EmailLayout.wrap(vi(s) ? "Hợp đồng đã ký" : "Agreement signed",
                        EmailLayout.p(vi(s) ? "Bản hợp đồng có chữ ký hai bên được đính kèm. Vui lòng lưu lại."
                                : "The agreement signed by both parties is attached. Please keep it.")),
                "MoovPark_Agreement.pdf", pdf);
    }

    /** MoovPark không nhận bản khách đã ký (sai thông tin): huỷ lượt này để khách ký bản mới. */
    public void reject(ContractKind kind, long subjectId, String ref) {
        ContractSigning s = signedByPartner(kind, subjectId, ref);
        s.setStatus(ContractSigning.VOIDED);
        signings.save(s);
        boolean vi = vi(s);
        // Affiliate tự bấm ký lại được; Master phải chờ MoovPark gửi bản mới.
        String next = kind == ContractKind.MASTER_AGREEMENT
                ? (vi ? "MoovPark sẽ gửi bạn bản mới để ký." : "MoovPark will send you a new copy to sign.")
                : (vi ? "Vui lòng kiểm tra lại hồ sơ rồi ký lại trên trang Affiliate."
                : "Please check your profile, then sign again on the Affiliate page.");
        mail(s.getSignerEmail(), vi ? "Hợp đồng cần ký lại" : "Your agreement needs a new signature",
                EmailLayout.p((vi ? "MoovPark chưa nhận bản bạn đã ký. " : "MoovPark could not accept the copy you signed. ") + next));
    }

    /** Thư mời Master vào Portal để ký. */
    public void invite(ContractSigning s) {
        boolean vi = vi(s);
        String url = portalUrl.replaceAll("/$", "") + "/master";
        mail(s.getSignerEmail(), vi ? "Mời ký thỏa thuận với MoovPark" : "Please sign your MoovPark agreement",
                EmailLayout.p((vi ? "Chào " : "Hello ") + esc(s.getSignerName()) + ",")
                        + EmailLayout.p(vi ? "Vui lòng đăng nhập Portal để đọc và ký thỏa thuận:"
                        : "Please sign in to the Portal to read and sign the agreement:")
                        + EmailLayout.p("<a href=\"" + url + "\">" + url + "</a>"));
    }

    /** {@code ref} là lượt người dùng đang xem: đã có lượt mới hơn thì không làm gì trên bản họ chưa thấy. */
    private ContractSigning open(ContractKind kind, long subjectId, String ref) {
        ContractSigning s = signings.findFirstByKindAndSubjectIdOrderByIdDesc(kind, subjectId).orElse(null);
        if (s == null || !s.isOpen() || !s.isWeb()) {
            throw new BusinessException("SIGNING_NOT_OPEN", "There is no agreement waiting to be signed here.");
        }
        if (!s.getEnvelopeId().equals(ref)) {
            throw new BusinessException("SIGNING_CHANGED", "The agreement changed. Close this window and open it again.");
        }
        return s;
    }

    private ContractSigning signedByPartner(ContractKind kind, long subjectId, String ref) {
        ContractSigning s = open(kind, subjectId, ref);
        if (s.getSignerSignedAt() == null) {
            throw new BusinessException("SIGNING_NOT_SIGNED_YET", "The partner has not signed yet.");
        }
        return s;
    }

    private ContractSigning awaitingSigner(ContractKind kind, long subjectId, String ref) {
        ContractSigning s = open(kind, subjectId, ref);
        if (s.getSignerSignedAt() != null) {
            throw new BusinessException("SIGNING_ALREADY_SIGNED", "You have already signed this agreement.");
        }
        return s;
    }

    private String note(ContractSigning s, ContractTermsService.Terms terms, String countersigned) {
        boolean vi = "vi".equals(terms.language());
        String consent = vi
                ? "Hai bên đồng ý rằng việc vẽ chữ ký trên hệ thống MoovPark và nhập mã xác nhận gửi tới email "
                + s.getSignerEmail() + " (Bên B), cùng chữ ký của người đại diện Bên A trên hệ thống, là hình thức xác nhận "
                + "sự chấp thuận của mỗi bên đối với văn bản này."
                : "The Parties agree that drawing a signature on the MoovPark system and entering the code sent to "
                + s.getSignerEmail() + " (Party B), together with the signature of Party A's representative on the system, "
                + "is how each Party confirms its acceptance of this document.";
        String trail = "";
        if (s.getSignerSignedAt() != null) {
            trail = (vi ? " Bên B ký lúc " : " Party B signed at ") + local(s.getSignerSignedAt()).format(MOMENT)
                    + " (UTC+7), IP " + s.getSignerIp() + ".";
        }
        return consent + trail + (countersigned == null ? "" : countersigned) + " [" + s.getEnvelopeId() + "]";
    }

    private ContractTermsService.Mark customer(ContractSigning s) {
        return s.getSignerSignedAt() == null ? blank()
                : new ContractTermsService.Mark(s.getSignatureImage(), local(s.getSignerSignedAt()).format(DAY), null, null);
    }

    private static ContractTermsService.Mark blank() {
        return new ContractTermsService.Mark(null, null, null, null);
    }

    private ContractTermsService.Terms terms(ContractSigning s) {
        try {
            return objectMapper.readValue(s.getTermsJson(), ContractTermsService.Terms.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not read the contract terms", e);
        }
    }

    private boolean vi(ContractSigning s) {
        return "vi".equals(terms(s).language());
    }

    private void mail(String to, String subject, String body) {
        email.sendEmail(to, subject, EmailLayout.wrap(subject, body));
    }

    private static String esc(String value) {
        return HtmlUtils.htmlEscape(value, "UTF-8");
    }

    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    private static LocalDateTime local(LocalDateTime server) {
        return server.atZone(ZoneId.systemDefault()).withZoneSameInstant(VIETNAM).toLocalDateTime();
    }

    private static String hash(ContractSigning s, String code) {
        return sha256(s.getEnvelopeId() + ":" + code);
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
