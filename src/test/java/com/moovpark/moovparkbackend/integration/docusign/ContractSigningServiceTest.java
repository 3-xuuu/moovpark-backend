package com.moovpark.moovparkbackend.integration.docusign;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.models.ContractSigning;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.models.MasterFranchise;
import com.moovpark.moovparkbackend.models.SignedDocument;
import com.moovpark.moovparkbackend.repositories.ContractSigningRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.SignedDocumentRepository;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import com.moovpark.moovparkbackend.services.signing.AgreementTerms;
import com.moovpark.moovparkbackend.services.signing.SignedDocumentService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ContractSigningServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 24);

    private final ContractTermsService contracts = new ContractTermsService(new PdfRenderSupport(), new ObjectMapper());
    private final ContractSigningRepository signings = mock(ContractSigningRepository.class);
    private final DocusignService docusign = mock(DocusignService.class);
    private final ContractSigningService service = new ContractSigningService(signings, mock(SignedDocumentService.class),
            docusign, contracts, new ObjectMapper(), mock(com.moovpark.moovparkbackend.services.signing.WebSigningService.class));

    private ContractSigning stored;

    @BeforeEach
    void docuSignIsOn() {
        ReflectionTestUtils.setField(contracts, "protectedRadiusKm", "3");
        ReflectionTestUtils.setField(contracts, "licensorAddressVi", "1 Đường Thử");
        ReflectionTestUtils.setField(service, "method", "docusign");
        when(docusign.isConfigured()).thenReturn(true);
        when(docusign.sendEnvelope(any(), any(), anyString(), anyString(), anyString(), any())).thenReturn("env-1", "env-2");
        when(docusign.envelopeState(anyString())).thenReturn(new DocusignService.EnvelopeState("sent", null, false));
        when(signings.findFirstByKindAndSubjectIdOrderByIdDesc(any(), any())).thenAnswer(c -> Optional.ofNullable(stored));
        when(signings.save(any())).thenAnswer(c -> {
            ContractSigning saved = c.getArgument(0);
            if (stored == null || ContractSigning.SENT.equals(saved.getStatus())) stored = saved;
            return saved;
        });
    }

    private static AffiliateAccount affiliate() {
        return AffiliateAccount.builder().id(5L).code("MOOV5").displayName("Nguyễn Văn An").email("an@example.com")
                .idNumber("079000000001").addressLine("2 Lê Lợi").province("Đà Nẵng")
                .bankName("Vietcombank").bankAccountNo("0123456789").build();
    }

    private static ContractTermsService.Terms master(LocalDate termStart) {
        return master(termStart, "vi");
    }

    private static ContractTermsService.Terms master(LocalDate termStart, String language) {
        MasterFranchise m = new MasterFranchise();
        m.setId(3L);
        m.setProvince("Đà Nẵng");
        m.setTermStart(termStart);
        m.setTermEnd(termStart.plusYears(1).minusDays(1));
        return AgreementTerms.master(m, new AgreementTerms.Party("Công ty Biển Xanh", "0400000000", "5 Bạch Đằng",
                "Trần Thị Bình", "Giám đốc", "binh@example.com", "0900000000", "1111, ACB"), TODAY, language);
    }

    @Test
    void bothAgreementsRenderCompletelyWithOneSignatureBlockPerParty() throws IOException {
        for (var terms : new ContractTermsService.Terms[]{AgreementTerms.affiliate(affiliate(), TODAY, "vi"), master(TODAY),
                AgreementTerms.affiliate(affiliate(), TODAY, "en"), master(TODAY, "en")}) {
            byte[] pdf = contracts.render(terms);
            assertEquals(2, contracts.signatureBlocks(pdf, terms.language()).size(), terms.template());
            String text = text(pdf);
            assertFalse(text.contains("{{") || text.contains("[……"), terms.template());
            assertTrue(text.contains(terms.values().get("partyName")), terms.template());
            assertTrue(terms.values().values().stream().allMatch(v -> v != null), terms.template());
        }
        assertTrue(text(contracts.render(master(TODAY))).replaceAll("\\s+", " ").contains("10 (mười) ngày làm việc"));
        assertTrue(text(contracts.render(master(TODAY, "en"))).replaceAll("\\s+", " ").contains("ten (10) working days"));
    }

    @Test
    void anAffiliateWithoutBankDetailsCannotSign() {
        AffiliateAccount account = affiliate();
        account.setBankAccountNo(" ");

        var error = assertThrows(BusinessException.class, () -> AgreementTerms.affiliate(account, TODAY, "vi"));

        assertTrue(error.getMessage().contains("bankAccountNo"));
    }

    @Test
    void reopeningUsesTheSameEnvelopeUntilTheDetailsChange() {
        var signer = new ContractSigningService.Signer("Nguyễn Văn An", "an@example.com");
        when(docusign.recipientView(anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn("https://sign.example");
        AffiliateAccount account = affiliate();

        var first = service.send(ContractKind.AFFILIATE_CONTRACT, 5, AgreementTerms.affiliate(account, TODAY, "vi"), signer,
                Set.of(), "s", "https://back");
        service.send(ContractKind.AFFILIATE_CONTRACT, 5, AgreementTerms.affiliate(account, TODAY.plusDays(1), "vi"), signer,
                Set.of(), "s", "https://back");

        assertEquals("https://sign.example", first.signingUrl());
        verify(docusign, times(1)).sendEnvelope(any(), any(), anyString(), anyString(), anyString(), any());
        verify(docusign, never()).voidOpenEnvelope(anyString());

        account.setBankAccountNo("999");
        service.send(ContractKind.AFFILIATE_CONTRACT, 5, AgreementTerms.affiliate(account, TODAY, "vi"), signer,
                Set.of(), "s", "https://back");

        verify(docusign).voidOpenEnvelope("env-1");
        verify(docusign, times(2)).sendEnvelope(any(), any(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void aSignedAgreementIsSentAgainOnlyForANewTerm() {
        var signer = new ContractSigningService.Signer("Trần Thị Bình", "binh@example.com");
        service.send(ContractKind.MASTER_AGREEMENT, 3, master(TODAY), signer, Set.of("termEnd"), "s", null);
        when(signings.findByEnvelopeId("env-1")).thenAnswer(c -> Optional.of(stored));
        service.applyEvent(new DocusignService.ForeignEvent("env-1", "completed"));
        assertNotNull(stored.getCompletedAt());

        var same = service.send(ContractKind.MASTER_AGREEMENT, 3, master(TODAY), signer, Set.of("termEnd"), "s", null);
        assertNotNull(same.completedAt());
        verify(docusign, times(1)).sendEnvelope(any(), any(), anyString(), anyString(), anyString(), isNull());

        service.send(ContractKind.MASTER_AGREEMENT, 3, master(TODAY.plusYears(1)), signer, Set.of("termEnd"), "s", null);
        verify(docusign, times(2)).sendEnvelope(any(), any(), anyString(), anyString(), anyString(), isNull());
    }

    @Test
    void theDrawnSignaturePdfIsKeptWithBothSignatures() throws IOException {
        var documents = mock(SignedDocumentRepository.class);
        var archive = new SignedDocumentService(documents, signings, mock(InvestmentRepository.class),
                mock(InvestmentDocumentAcceptanceRepository.class), docusign, contracts);
        Investment investment = Investment.builder().id(9).country("VN").legalEntityName("Công ty Biển Xanh")
                .legalRepresentative("Trần Thị Bình").registeredAddress("5 Bạch Đằng").centerAddress("6 Trần Phú")
                .centerModel("STANDARD").build();
        contracts.freeze(investment, "vi");
        var signature = new InvestmentDocumentAcceptance();
        signature.setSignatureImage(png());
        signature.setAcceptedAt(LocalDateTime.of(2026, 12, 24, 3, 0));
        signature.setIpAddress("203.0.113.9");
        investment.setCountersignedAt(LocalDateTime.of(2026, 12, 25, 3, 0));

        archive.storeDrawn(investment, signature, png());

        var saved = ArgumentCaptor.forClass(SignedDocument.class);
        verify(documents).save(saved.capture());
        byte[] pdf = Base64.getDecoder().decode(saved.getValue().getContent());
        assertEquals(SignedDocument.DRAWN, saved.getValue().getMethod());
        assertTrue(text(pdf).contains("203.0.113.9"));
        assertEquals(2, images(pdf));
    }

    @ParameterizedTest
    @CsvSource({"vi,", "en,", "vi,MOOVOS_FRANCHISE", "en,MOOVOS_FRANCHISE"})
    void everyInvestorTemplateTakesTheDrawnSignature(String locale, String productLine) throws IOException {
        ReflectionTestUtils.setField(contracts, "licensorAddressEn", "1 Test Road");
        Investment investment = Investment.builder().id(9).country("VN").productLine(productLine).legalEntityName("Công ty Biển Xanh")
                .legalRepresentative("Trần Thị Bình").registeredAddress("5 Bạch Đằng").centerAddress("6 Trần Phú")
                .centerModel("STANDARD").build();
        var terms = contracts.freeze(investment, locale);
        var mark = new ContractTermsService.Mark(png(), "24/12/2026", "Trần Thị Bình", "Giám đốc");

        byte[] pdf = contracts.renderSigned(terms, mark, mark, "note");

        assertEquals(2, images(pdf), terms.template());
        assertFalse(text(pdf).contains("_____"), terms.template());
    }

    @Test
    void anUnchangedEmailInvitationIsResentAndASignedOneIsNotSilentlyReplaced() {
        var signer = new ContractSigningService.Signer("Trần Thị Bình", "binh@example.com");
        service.send(ContractKind.MASTER_AGREEMENT, 3, master(TODAY), signer, Set.of("termEnd"), "s", null);
        service.send(ContractKind.MASTER_AGREEMENT, 3, master(TODAY), signer, Set.of("termEnd"), "s", null);
        verify(docusign).resend("env-1");

        stored.setSignerSignedAt(LocalDateTime.now());
        var changed = new ContractSigningService.Signer("Người Khác", "khac@example.com");

        var error = assertThrows(BusinessException.class, () -> service.send(ContractKind.MASTER_AGREEMENT, 3,
                master(TODAY), changed, Set.of("termEnd"), "s", null));

        assertEquals("SIGNING_ALREADY_SIGNED", error.getErrorCode());
        verify(docusign, never()).voidOpenEnvelope(anyString());
    }

    @Test
    void aSignatureImagePointingElsewhereIsNotStored() {
        var documents = mock(SignedDocumentRepository.class);
        var archive = new SignedDocumentService(documents, signings, mock(InvestmentRepository.class),
                mock(InvestmentDocumentAcceptanceRepository.class), docusign, contracts);
        Investment investment = Investment.builder().id(9).country("VN").legalEntityName("A").legalRepresentative("B")
                .registeredAddress("C").centerAddress("D").centerModel("STANDARD").build();
        contracts.freeze(investment, "vi");
        var signature = new InvestmentDocumentAcceptance();
        signature.setSignatureImage("http://169.254.169.254/latest/meta-data");
        signature.setAcceptedAt(LocalDateTime.now());

        archive.storeDrawn(investment, signature, null);

        verify(documents, never()).save(any());
    }

    private static String png() throws IOException {
        var out = new ByteArrayOutputStream();
        var image = new BufferedImage(120, 40, BufferedImage.TYPE_INT_RGB);
        image.setRGB(10, 10, 0xFFFFFF);
        ImageIO.write(image, "png", out);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
    }

    /** Số lần ảnh được vẽ: hai ảnh giống hệt nhau vẫn có thể dùng chung một đối tượng trong PDF. */
    private static int images(byte[] pdf) throws IOException {
        int[] count = {0};
        try (PDDocument doc = PDDocument.load(pdf)) {
            for (PDPage page : doc.getPages()) {
                var engine = new org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine(page) {
                    @Override public void drawImage(org.apache.pdfbox.pdmodel.graphics.image.PDImage image) { count[0]++; }
                    @Override public void appendRectangle(java.awt.geom.Point2D a, java.awt.geom.Point2D b,
                                                          java.awt.geom.Point2D c, java.awt.geom.Point2D d) {}
                    @Override public void clip(int windingRule) {}
                    @Override public void moveTo(float x, float y) {}
                    @Override public void lineTo(float x, float y) {}
                    @Override public void curveTo(float a, float b, float c, float d, float e, float f) {}
                    @Override public java.awt.geom.Point2D getCurrentPoint() { return new java.awt.geom.Point2D.Float(); }
                    @Override public void closePath() {}
                    @Override public void endPath() {}
                    @Override public void strokePath() {}
                    @Override public void fillPath(int windingRule) {}
                    @Override public void fillAndStrokePath(int windingRule) {}
                    @Override public void shadingFill(org.apache.pdfbox.cos.COSName name) {}
                };
                engine.processPage(page);
            }
        }
        return count[0];
    }

    private static String text(byte[] pdf) throws IOException {
        try (PDDocument doc = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }
}
