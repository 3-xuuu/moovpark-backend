package com.moovpark.moovparkbackend.services.signing;

import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.moovpark.moovparkbackend.integration.docusign.DocusignService;
import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.models.SignedDocument;
import com.moovpark.moovparkbackend.repositories.ContractSigningRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.SignedDocumentRepository;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Giữ bản PDF đã ký trên hệ thống của mình: bản DocuSign được tải về sau khi ký xong, bản ký tay
 * trên Portal được dựng lúc ký. DocuSign không còn là nơi duy nhất giữ hợp đồng.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SignedDocumentService {

    private static final long MAX_SIGNATURE_PIXELS = 16_000_000;
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    /** Chỉ ảnh nhúng sẵn: ảnh chữ ký do trình duyệt gửi lên không được trỏ đi nơi khác. */
    private static final Pattern IMAGE_URI = Pattern.compile("^data:image/(png|jpeg);base64,[A-Za-z0-9+/]+={0,2}$");

    private final SignedDocumentRepository documents;
    private final ContractSigningRepository signings;
    private final InvestmentRepository investments;
    private final InvestmentDocumentAcceptanceRepository acceptances;
    private final DocusignService docusign;
    private final ContractTermsService contractTerms;

    /** Phong bì không còn trên DocuSign (vd của tài khoản demo): không tải lại nữa cho tới lần khởi động sau. */
    private final Set<String> gone = ConcurrentHashMap.newKeySet();

    public Optional<byte[]> latest(ContractKind kind, long subjectId) {
        return documents.findFirstByKindAndSubjectIdOrderByIdDesc(kind, subjectId).map(SignedDocumentService::bytes);
    }

    public boolean exists(ContractKind kind, long subjectId) {
        return documents.existsByKindAndSubjectId(kind, subjectId);
    }

    /** Bản của một phong bì đã ký xong: đã lưu thì lấy bản lưu, chưa thì tải từ DocuSign rồi lưu. */
    public byte[] envelopeCopy(ContractKind kind, long subjectId, String envelopeId) {
        return documents.findByEnvelopeId(envelopeId).map(SignedDocumentService::bytes).orElseGet(() -> {
            byte[] pdf = docusign.combinedPdf(envelopeId);
            store(kind, subjectId, SignedDocument.DOCUSIGN, envelopeId, pdf);
            return pdf;
        });
    }

    /**
     * Dựng và lưu hợp đồng có chữ ký vẽ tay. Lỗi ở đây chỉ ghi log: chữ ký của khách đã được nhận.
     *
     * @param sealUri ảnh chữ ký/con dấu của MoovPark; null khi chưa đối ứng hoặc đối ứng không kèm ảnh.
     */
    public void storeDrawn(Investment i, InvestmentDocumentAcceptance signature, String sealUri) {
        try {
            ContractTermsService.Terms terms = contractTerms.frozen(i);
            String drawn = signature == null ? null : imageUri(signature.getSignatureImage());
            if (terms == null || drawn == null || signature.getAcceptedAt() == null) return;
            boolean vi = "vi".equals(terms.language());
            LocalDateTime signedAt = signature.getAcceptedAt();
            LocalDateTime countersignedAt = i.getCountersignedAt();
            var licensee = new ContractTermsService.Mark(drawn, local(signedAt).format(DAY),
                    terms.values().get("representative"), terms.values().get("representativeTitle"));
            var licensor = new ContractTermsService.Mark(imageUri(sealUri),
                    countersignedAt == null ? null : local(countersignedAt).format(DAY), null, null);
            String note = (vi ? "Bản ký điện tử trên MoovPark Portal. Bên B ký lúc " : "Signed electronically on the MoovPark Portal. Party B signed at ")
                    + local(signedAt).format(MOMENT) + " (UTC+7), IP " + signature.getIpAddress() + "."
                    + (countersignedAt == null ? ""
                    : (vi ? " Bên A xác nhận lúc " : " Party A confirmed at ") + local(countersignedAt).format(MOMENT) + " (UTC+7).");
            store(ContractKind.INVESTOR_CONTRACT, i.getId(), SignedDocument.DRAWN, null,
                    contractTerms.renderSigned(terms, licensor, licensee, note));
        } catch (RuntimeException e) {
            log.error("Could not store the signed contract of investment {}", i.getId(), e);
        }
    }

    /** Lưu bù: bản ký tay dựng lỗi, và phong bì đã ký xong mà chưa tải về (webhook lỡ, DocuSign tạm lỗi). */
    @Scheduled(initialDelayString = "${app.docusign.archive-initial-delay-ms:60000}",
            fixedDelayString = "${app.docusign.archive-delay-ms:300000}")
    public void archivePending() {
        // Dựng bù không có ảnh con dấu; ghi chú cuối văn bản vẫn nêu giờ MoovPark xác nhận.
        investments.findDrawnWithoutCopy().forEach(i -> acceptances
                .findByInvestmentIdAndDocumentCodeIgnoreCase(i.getId(), "CONTRACT")
                .ifPresent(signature -> storeDrawn(i, signature, null)));
        if (!docusign.isConfigured()) return;
        investments.findSignedWithoutCopy().forEach(i ->
                keep(ContractKind.INVESTOR_CONTRACT, i.getId(), i.getDocusignEnvelopeId()));
        signings.findCompletedWithoutCopy().forEach(s ->
                keep(s.getKind(), s.getSubjectId(), s.getEnvelopeId()));
    }

    private void keep(ContractKind kind, long subjectId, String envelopeId) {
        if (gone.contains(envelopeId)) return;
        try {
            envelopeCopy(kind, subjectId, envelopeId);
        } catch (RuntimeException e) {
            log.warn("Could not archive DocuSign envelope {}: {}", envelopeId, e.getMessage());
            forgetIfGone(envelopeId);
        }
    }

    private void forgetIfGone(String envelopeId) {
        try {
            if (docusign.envelopeState(envelopeId).gone()) gone.add(envelopeId);
        } catch (RuntimeException unknown) {
            log.debug("Could not check DocuSign envelope {}: {}", envelopeId, unknown.getMessage());
        }
    }

    void store(ContractKind kind, long subjectId, String method, String envelopeId, byte[] pdf) {
        if (pdf == null || pdf.length == 0) throw new IllegalStateException("Signed document is empty");
        SignedDocument doc = new SignedDocument();
        doc.setKind(kind);
        doc.setSubjectId(subjectId);
        doc.setMethod(method);
        doc.setEnvelopeId(envelopeId);
        doc.setContent(Base64.getEncoder().encodeToString(pdf));
        doc.setSha256(sha256(pdf));
        doc.setCreatedAt(LocalDateTime.now());
        try {
            documents.save(doc);
        } catch (DataIntegrityViolationException alreadyStored) {
            log.debug("Envelope {} was stored by another request", envelopeId);
        }
    }

    private static byte[] bytes(SignedDocument doc) {
        return Base64.getDecoder().decode(doc.getContent());
    }

    /** Chữ ký vẽ từ trình duyệt: data URI PNG/JPEG và giải mã ra được ảnh, không thì lúc dựng PDF mới lỗi. */
    public static boolean isDrawnImage(String value) {
        if (imageUri(value) == null) return false;
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(
                Base64.getDecoder().decode(value.substring(value.indexOf(',') + 1))))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) return false;
            var reader = readers.next();
            try {
                reader.setInput(in);
                // Đọc kích thước trước khi giải mã: ảnh nén nhỏ có thể khai kích thước khổng lồ.
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_SIGNATURE_PIXELS) return false;
                return reader.read(0) != null;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException unreadable) {
            return false;
        }
    }

    private static String imageUri(String value) {
        return value != null && IMAGE_URI.matcher(value).matches() ? value : null;
    }

    private static LocalDateTime local(LocalDateTime server) {
        return server.atZone(ZoneId.systemDefault()).withZoneSameInstant(VIETNAM).toLocalDateTime();
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
