package com.moovpark.moovparkbackend.services.portal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Contracts are filled from the profile, and cannot be signed while anything is missing. */
class ContractTermsServiceTest {

    private static final Map<String, String> SLOTS = Map.ofEntries(
            Map.entry("[Ngày/Tháng/Năm]", "effectiveDate"), Map.entry("[DD/MM/YYYY]", "effectiveDate"),
            Map.entry("[Điền địa chỉ công ty tại Việt Nam]", "licensorAddress"), Map.entry("[Insert Singapore Address]", "licensorAddress"),
            Map.entry("[Tên Công ty/Cá nhân]", "licenseeName"), Map.entry("[Tên Công ty/Đối tác]", "licenseeName"),
            Map.entry("[Company/Individual Name]", "licenseeName"), Map.entry("[Company/Partner Name]", "licenseeName"),
            Map.entry("[TÊN BÊN NHẬN CẤP PHÉP]", "licenseeName"), Map.entry("[LICENSEE NAME]", "licenseeName"),
            Map.entry("[Điền địa chỉ]", "licenseeAddress"), Map.entry("[Insert Address]", "licenseeAddress"),
            Map.entry("[Tên người đại diện]", "representative"), Map.entry("[Name of Representative]", "representative"),
            Map.entry("[Chức vụ]", "representativeTitle"), Map.entry("[Title]", "representativeTitle"),
            Map.entry("[Điền đầy đủ địa chỉ của Trung tâm]", "centerAddress"), Map.entry("[Insert Full Address of the Center]", "centerAddress"),
            Map.entry("[Điền số, ví dụ: 3]", "radiusKm"), Map.entry("[Insert Number, e.g., 3]", "radiusKm"));

    private final ContractTermsService service = new ContractTermsService(new PdfRenderSupport(), new ObjectMapper());

    @BeforeEach
    void moovParkSide() {
        ReflectionTestUtils.setField(service, "licensorAddressVi", "1 Đường Thử, Việt Nam");
        ReflectionTestUtils.setField(service, "licensorAddressEn", "1 Test Road, Singapore");
        ReflectionTestUtils.setField(service, "protectedRadiusKm", "7");
    }

    @ParameterizedTest
    @ValueSource(strings = {"licensing_agreement_vi", "licensing_agreement_en", "franchise_agreement_vi", "franchise_agreement_en"})
    void wordingIsExactlyTheOriginalContract(String name) throws IOException {
        String original = text(getClass().getResourceAsStream("/documents/" + name + ".pdf").readAllBytes()).replaceAll("\\s+", " ");
        for (var slot : SLOTS.entrySet()) original = original.replace(slot.getKey(), "{{" + slot.getValue() + "}}");
        String template = new String(getClass().getResourceAsStream("/documents/" + name + ".html").readAllBytes(), StandardCharsets.UTF_8)
                .replaceAll("(?s)<!--.*?-->|<[^>]+>", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");

        assertThat(letters(template)).isEqualTo(letters(original));
    }

    @ParameterizedTest
    @CsvSource({"MOOVPARK_LICENSING,vi", "MOOVPARK_LICENSING,en", "MOOVOS_FRANCHISE,vi", "MOOVOS_FRANCHISE,en"})
    void filledContractHasNoBlanksAndOneSignaturePage(String productLine, String language) throws IOException {
        Investment i = complete(productLine);

        byte[] pdf = service.render(service.freeze(i, language));

        String text = text(pdf).replaceAll("\\s+", " ");
        assertThat(text).contains("Công ty Thử & Nghiệm", "Nguyễn Văn Ánh", "9 Phố Trụ Sở").doesNotContain("{{", "……");
        // The price list link is the only bracketed text of the original that is not a blank; it may wrap.
        assertThat(text.replace(" ", "").replace("[https://www.moovpark.com/pricing]", "")).doesNotContain("[");
        if (productLine.equals("MOOVPARK_LICENSING")) assertThat(text).contains("5 Phố Trung Tâm", " 7 ");
        var blocks = service.signatureBlocks(pdf, language);
        assertThat(blocks).hasSize(2);
        assertThat(blocks.stream().flatMap(b -> List.of(b.signature(), b.name(), b.title(), b.date()).stream())
                .map(ContractTermsService.Spot::page).distinct()).hasSize(1);
        assertThat(blocks.get(0).date().y()).isLessThan(blocks.get(1).signature().y());
        assertThat(blocks.get(1).signature().y()).isLessThan(blocks.get(1).name().y());
    }

    /** Bản 12/2026 chỉ được khác bản gốc đúng những chỗ liệt kê ở đây. */
    @ParameterizedTest
    @ValueSource(strings = {"vi", "en"})
    void newLicensingWordingOnlyChangesTheApprovedPassages(String language) throws IOException {
        String original = text(getClass().getResourceAsStream("/documents/licensing_agreement_" + language + ".pdf").readAllBytes()).replaceAll("\\s+", " ");
        Map<String, String> amendments = language.equals("vi")
                ? Map.of("trị giá $10.000 ngay", "trị giá {{licenseFee}} (mô hình {{modelName}}) ngay")
                : Map.of("fee of $10.000 shall", "fee of {{licenseFee}} ({{modelName}} model) shall", "fee of $1.200 shall", "fee of $1,200 shall");
        for (var amendment : amendments.entrySet()) {
            assertThat(original).contains(amendment.getKey());
            original = original.replace(amendment.getKey(), amendment.getValue());
        }
        for (var slot : SLOTS.entrySet()) original = original.replace(slot.getKey(), "{{" + slot.getValue() + "}}");
        String template = new String(getClass().getResourceAsStream("/documents/licensing_agreement_2026_" + language + ".html").readAllBytes(), StandardCharsets.UTF_8)
                .replaceAll("(?s)<!--.*?-->|<[^>]+>", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");

        assertThat(letters(template)).isEqualTo(letters(original));
    }

    @ParameterizedTest
    @CsvSource({"RESORT,vi,$5.000,Moov Island", "RESORT,en,'$5,000',Moov Island", "STANDARD,vi,$10.000,Moov Nest", "FLAGSHIP,en,'$10,000',Moov Planet"})
    void licenceFeeFollowsTheModel(String model, String language, String fee, String name) throws IOException {
        Investment i = complete("MOOVPARK_LICENSING");
        i.setCenterModel(model);

        assertThat(text(service.render(service.freeze(i, language))).replaceAll("\\s+", " ")).contains(fee, name);
    }

    /** Bản theo file 24/12: không thu riêng phí Moov OS, royalty 5% tổng doanh thu, toà án TP.HCM. */
    @ParameterizedTest
    @CsvSource({"vi,tổng doanh thu thực thu,Tòa án nhân dân", "en,total monthly collected revenue,People's Court"})
    void licensingFollowsTheNewFile(String language, String royaltyBase, String court) throws IOException {
        Investment i = complete("MOOVPARK_LICENSING");

        String text = text(service.render(service.freeze(i, language))).replaceAll("\\s+", " ");

        assertThat(text).contains(royaltyBase, court, "L&A").doesNotContain("1.200", "1,200", "VIAC", "Singapore Holding", "☐");
    }

    /** Mẫu tiếng Anh ghi sẵn địa chỉ pháp nhân Việt Nam: chưa cấu hình địa chỉ tiếng Anh vẫn ký được. */
    @Test
    void englishLicensingDoesNotWaitForTheEnglishLicensorAddress() {
        ReflectionTestUtils.setField(service, "licensorAddressEn", "");

        assertThat(service.readiness(complete("MOOVPARK_LICENSING"), "en").missing()).isEmpty();
    }

    @Test
    void licensingCannotBeSignedWithoutAModel() {
        Investment i = complete("MOOVPARK_LICENSING");
        i.setCenterModel(null);

        assertThat(service.readiness(i, "vi").missing()).containsExactly("centerModel");
        assertThat(service.readiness(i, "vi").waitingForMoovPark()).isFalse();
        assertThatThrownBy(() -> service.freeze(i, "vi")).isInstanceOf(BusinessException.class);
    }

    @Test
    void contractFrozenOnTheOldTemplateKeepsItsWording() throws IOException {
        var old = new ContractTermsService.Terms("licensing_agreement_vi", "vi", Map.of("licenseeName", "Công ty Cũ"));

        assertThat(text(service.render(old)).replaceAll("\\s+", " ")).contains("Công ty Cũ", "$10.000").doesNotContain("mô hình Moov");
    }

    @Test
    void missingInvestorValuesBlockSigning() {
        Investment i = complete("MOOVPARK_LICENSING");
        i.setRegisteredAddress(" ");
        i.setCenterAddress(null);
        i.setPremisesStatus("SEEKING_SITE");

        assertThat(service.readiness(i, "vi").missing()).containsExactly("registeredAddress", "centerAddress");
        assertThatThrownBy(() -> service.freeze(i, "vi")).isInstanceOf(BusinessException.class);
        assertThat(i.getContractTerms()).isNull();
    }

    @Test
    void premisesAddressIsTheCenterOnlyWhenTheInvestorHasASite() {
        Investment i = complete("MOOVPARK_LICENSING");
        i.setCenterAddress(null);
        i.setAddress("8 Phố Mặt Bằng");
        i.setPremisesStatus("HAS_SITE");

        assertThat(service.freeze(i, "vi").values()).containsEntry("centerAddress", "8 Phố Mặt Bằng");
    }

    @Test
    void missingMoovParkValuesBlockOnlyTheContractsThatNeedThem() {
        ReflectionTestUtils.setField(service, "protectedRadiusKm", "");
        ReflectionTestUtils.setField(service, "licensorAddressEn", "");

        assertThat(service.readiness(complete("MOOVPARK_LICENSING"), "vi").waitingForMoovPark()).isTrue();
        assertThat(service.readiness(complete("MOOVOS_FRANCHISE"), "en").waitingForMoovPark()).isTrue();
        assertThat(service.readiness(complete("MOOVOS_FRANCHISE"), "vi").ready()).isTrue();
    }

    @Test
    void signedContractDoesNotChangeWithTheProfile() throws IOException {
        Investment i = complete("MOOVOS_FRANCHISE");
        service.freeze(i, "vi");
        i.setLegalEntityName("Công ty Đổi Tên");

        assertThat(text(service.preview(i, "en"))).contains("Công ty Thử & Nghiệm").doesNotContain("Đổi Tên");
    }

    @Test
    void profileTextCannotInjectMarkup() throws IOException {
        Investment i = complete("MOOVOS_FRANCHISE");
        i.setLegalEntityName("<b>A</b> $1 {{radiusKm}}");

        assertThat(text(service.preview(i, "vi"))).contains("<b>A</b> $1 {{radiusKm}}");
    }

    @Test
    void handSignedCopyIsTheFilledContract() throws IOException {
        Investment i = complete("MOOVOS_FRANCHISE");
        service.freeze(i, "vi");
        i.setCountersignedAt(LocalDateTime.of(2026, 12, 23, 9, 0));
        var acceptance = new InvestmentDocumentAcceptance();
        acceptance.setSignatureImage("data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");
        acceptance.setAcceptedAt(LocalDateTime.of(2026, 12, 22, 9, 0));

        String text = text(new ContractPdfService(service).renderSignatureCertificate(i, acceptance, "vi"));

        assertThat(text).contains("MGP-LEG-004", "22/12/2026", "23/12/2026");
    }

    @Test
    void downloadBeforeSigningIsTheFilledDraftAndOldSignaturesKeepTheirFile() throws IOException {
        Investment i = complete("MOOVOS_FRANCHISE");
        var pdfs = new ContractPdfService(service);

        assertThat(text(pdfs.renderSignatureCertificate(i, null, "vi"))).contains("Công ty Thử & Nghiệm");

        i.setCountersignedAt(LocalDateTime.of(2026, 1, 5, 9, 0));
        assertThat(text(pdfs.renderSignatureCertificate(i, null, "vi"))).contains("05/01/2026").doesNotContain("Công ty Thử & Nghiệm");
    }

    @Test
    void namesInOtherScriptsAreStampedOnTheSignedCopy() throws IOException {
        Investment i = complete("MOOVOS_FRANCHISE");
        i.setLegalRepresentative("สมชาย 王伟 Lee \uD83D\uDE00");
        service.freeze(i, "vi");
        var acceptance = new InvestmentDocumentAcceptance();
        acceptance.setSignatureImage("data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");
        acceptance.setAcceptedAt(LocalDateTime.of(2026, 12, 22, 9, 0));

        String text = text(new ContractPdfService(service).renderSignatureCertificate(i, acceptance, "vi")).replace(" ", "");

        assertThat(text.substring(text.lastIndexOf("Họvàtên:"))).contains("王伟Lee");
    }

    @Test
    void controlCharactersDoNotBreakTheContract() throws IOException {
        Investment i = complete("MOOVOS_FRANCHISE");
        i.setRegisteredAddress("9 Phố\u000BTrụ Sở\uD83D");

        assertThat(text(service.render(service.freeze(i, "vi")))).contains("9 Phố Trụ Sở");
        i.setRegisteredAddress("\u000B");
        i.setContractTerms(null);
        assertThat(service.readiness(i, "vi").missing()).containsExactly("registeredAddress");
    }

    @Test
    void versionFollowsWhatIsPrinted() {
        Investment i = complete("MOOVPARK_LICENSING");
        String read = service.version(i, "vi");

        assertThat(service.version(i, "en")).isNotEqualTo(read);
        i.setCenterAddress("6 Phố Khác");
        assertThat(service.version(i, "vi")).isNotEqualTo(read);
        i.setCenterAddress("5 Phố Trung Tâm");
        service.freeze(i, "vi");
        assertThat(service.version(i, "vi")).isEqualTo(read);
    }

    @Test
    void anOpenEnvelopeStaysSignableInAnotherLanguage() {
        ReflectionTestUtils.setField(service, "licensorAddressEn", "");
        Investment i = complete("MOOVOS_FRANCHISE");
        service.freeze(i, "vi");
        i.setDocusignEnvelopeId("env");
        i.setDocusignStatus("sent");
        assertThat(service.readiness(i, "en").ready()).isTrue();

        i.setDocusignStatus("declined");
        assertThat(service.readiness(i, "en").ready()).isFalse();
    }

    private static Investment complete(String productLine) {
        return Investment.builder().productLine(productLine).legalEntityName("Công ty Thử & Nghiệm").legalRepresentative("Nguyễn Văn Ánh")
                .registeredAddress("9 Phố Trụ Sở").centerAddress("5 Phố Trung Tâm").centerModel("STANDARD").build();
    }

    private static String text(byte[] pdf) throws IOException {
        try (PDDocument doc = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    private static String letters(String text) {
        return text.replaceAll("[\\s\u200b\u00a0●]+", "");
    }
}
