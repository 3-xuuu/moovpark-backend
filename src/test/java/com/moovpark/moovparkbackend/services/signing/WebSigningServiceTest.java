package com.moovpark.moovparkbackend.services.signing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.assessment.SignatureInk;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.docusign.ContractSigningService;
import com.moovpark.moovparkbackend.integration.docusign.DocusignService;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.models.ContractSigning;
import com.moovpark.moovparkbackend.repositories.ContractSigningRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WebSigningServiceTest {

    private static final ContractKind KIND = ContractKind.AFFILIATE_CONTRACT;
    private static final SignatureInk INK = new SignatureInk(400, 150,
            List.of(List.of(new double[]{20, 80}, new double[]{200, 40}, new double[]{300, 90})));

    private final ContractTermsService contracts = new ContractTermsService(new PdfRenderSupport(), new ObjectMapper());
    private final ContractSigningRepository signings = mock(ContractSigningRepository.class);
    private final SignedDocumentService documents = mock(SignedDocumentService.class);
    private final EmailService email = mock(EmailService.class);
    private final DocusignService docusign = mock(DocusignService.class);
    private final WebSigningService web = new WebSigningService(signings, documents, contracts, email, new ObjectMapper());
    private final ContractSigningService signing = new ContractSigningService(signings, documents, docusign, contracts,
            new ObjectMapper(), web);

    private ContractSigning stored;
    private int attempts;

    @BeforeEach
    void webIsOn() {
        ReflectionTestUtils.setField(web, "portalUrl", "https://portal.example.com");
        ReflectionTestUtils.setField(web, "adminEmail", "boss@example.com");
        when(signings.findFirstByKindAndSubjectIdOrderByIdDesc(any(), any())).thenAnswer(c -> Optional.ofNullable(stored));
        when(signings.save(any())).thenAnswer(c -> stored = c.getArgument(0));
        when(signings.countOtpAttempt(any(), anyInt())).thenAnswer(c -> attempts < (int) c.getArgument(1) ? ++attempts : 0);
    }

    private ContractSigningService.View send() {
        var account = AffiliateAccount.builder().id(5L).code("MOOV5").displayName("Nguyễn Văn An").email("an@example.com")
                .idNumber("079000000001").addressLine("2 Lê Lợi").province("Đà Nẵng")
                .bankName("Vietcombank").bankAccountNo("0123456789").build();
        return signing.send(KIND, 5L, AgreementTerms.affiliate(account, LocalDate.of(2026, 12, 26), "vi"),
                new ContractSigningService.Signer("Nguyễn Văn An", "an@example.com"), Set.of(), "Agreement",
                "https://example.com/return");
    }

    private String mailedCode() {
        var body = ArgumentCaptor.forClass(String.class);
        verify(email).sendEmail(eq("an@example.com"), anyString(), body.capture());
        var found = Pattern.compile(">(\\d{6})<").matcher(body.getValue());
        assertTrue(found.find(), "email has no code");
        return found.group(1);
    }

    private static String text(byte[] pdf) throws IOException {
        try (PDDocument doc = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(doc).replaceAll("\\s+", " ");
        }
    }

    @Test
    void signsAndCountersignsWithoutDocuSign() throws IOException {
        var view = send();
        assertEquals("web", view.method());
        assertTrue(stored.isWeb());
        assertTrue(text(web.preview(KIND, 5L, ref())).contains("an@example.com (Bên B)"));

        web.sendCode(KIND, 5L, ref());
        String code = mailedCode();
        assertThrows(BusinessException.class, () -> web.countersign(KIND, 5L, ref(), INK, "admin@example.com"));
        web.sign(KIND, 5L, ref(), code, INK, "1.2.3.4", "Test");
        assertNotNull(stored.getSignerSignedAt());
        assertThrows(BusinessException.class, () -> web.sign(KIND, 5L, ref(), code, INK, "1.2.3.4", "Test"));

        web.countersign(KIND, 5L, ref(), INK, "admin@example.com");
        assertTrue(stored.isCompleted());
        var pdf = ArgumentCaptor.forClass(byte[].class);
        verify(documents).store(eq(KIND), eq(5L), eq("DRAWN"), eq(stored.getEnvelopeId()), pdf.capture());
        String signed = text(pdf.getValue());
        assertTrue(signed.contains("IP 1.2.3.4") && !signed.contains("admin@example.com"), signed);
        assertEquals("admin@example.com", stored.getCountersignedBy());
        verify(email).sendEmailWithPdfAttachment(eq("an@example.com"), anyString(), anyString(), anyString(), any());
        verifyNoInteractions(docusign);
    }

    @Test
    void locksAfterFiveWrongCodes() {
        send();
        web.sendCode(KIND, 5L, ref());
        String code = mailedCode();
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            assertEquals("SIGNING_CODE_WRONG", error(wrong));
        }
        assertEquals("SIGNING_CODE_LOCKED", error(code));
        verify(documents, never()).store(any(), org.mockito.ArgumentMatchers.anyLong(), anyString(), anyString(), any());
    }

    @Test
    void refusesASecondCodeWithinAMinute() {
        send();
        web.sendCode(KIND, 5L, ref());
        assertThrows(BusinessException.class, () -> web.sendCode(KIND, 5L, ref()));
    }

    @Test
    void stopsSendingCodesAfterTheDailyLimit() {
        send();
        for (int i = 0; i < WebSigningService.MAX_CODES_PER_DAY; i++) {
            web.sendCode(KIND, 5L, ref());
            stored.setOtpSentAt(stored.getOtpSentAt().minusMinutes(2));
        }
        assertEquals("SIGNING_CODE_LIMIT",
                assertThrows(BusinessException.class, () -> web.sendCode(KIND, 5L, ref())).getErrorCode());
    }

    @Test
    void aRejectedSignatureCanBeSignedAgain() {
        send();
        web.sendCode(KIND, 5L, ref());
        web.sign(KIND, 5L, ref(), mailedCode(), INK, "1.2.3.4", "Test");
        var first = stored.getEnvelopeId();
        web.reject(KIND, 5L, ref());
        send();
        assertTrue(stored.isOpen() && !stored.getEnvelopeId().equals(first));
    }

    @Test
    void anOpenDocuSignEnvelopeIsNotOfferedAsWebSigning() {
        stored = new ContractSigning();
        stored.setEnvelopeId("env-old");
        stored.setStatus(ContractSigning.SENT);
        stored.setTermsJson("{\"template\":\"affiliate_contract_vi\",\"language\":\"vi\",\"values\":{}}");
        assertEquals("docusign", signing.status(KIND, 5L).method());
    }

    @Test
    void actsOnlyOnTheVersionTheUserSaw() {
        send();
        String seen = ref();
        web.sendCode(KIND, 5L, seen);
        web.sign(KIND, 5L, seen, mailedCode(), INK, "1.2.3.4", "Test");
        stored.setEnvelopeId("web-newer");
        assertEquals("SIGNING_CHANGED", assertThrows(BusinessException.class,
                () -> web.countersign(KIND, 5L, seen, INK, "admin@example.com")).getErrorCode());
        assertEquals("SIGNING_CHANGED",
                assertThrows(BusinessException.class, () -> web.reject(KIND, 5L, seen)).getErrorCode());
    }

    @Test
    void refusesWordingThatChangedAfterSigning() {
        send();
        web.sendCode(KIND, 5L, ref());
        web.sign(KIND, 5L, ref(), mailedCode(), INK, "1.2.3.4", "Test");
        stored.setBodySha256("0".repeat(64));
        assertEquals("SIGNING_TEMPLATE_CHANGED", assertThrows(BusinessException.class,
                () -> web.countersign(KIND, 5L, ref(), INK, "admin@example.com")).getErrorCode());
    }

    @Test
    void cannotSendBackWhatWasNeverSigned() {
        send();
        assertEquals("SIGNING_NOT_SIGNED_YET",
                assertThrows(BusinessException.class, () -> web.reject(KIND, 5L, ref())).getErrorCode());
    }

    @Test
    void theDailyLimitResetsAfterADay() {
        send();
        for (int i = 0; i < WebSigningService.MAX_CODES_PER_DAY; i++) {
            web.sendCode(KIND, 5L, ref());
            stored.setOtpSentAt(stored.getOtpSentAt().minusMinutes(2));
        }
        stored.setOtpWindowAt(stored.getOtpWindowAt().minusDays(2));
        web.sendCode(KIND, 5L, ref());
        assertEquals(1, stored.getOtpSends());
    }

    private String ref() {
        return stored.getEnvelopeId();
    }

    private String error(String code) {
        return assertThrows(BusinessException.class, () -> web.sign(KIND, 5L, ref(), code, INK, "1.2.3.4", "Test")).getErrorCode();
    }
}
