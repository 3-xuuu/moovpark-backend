package com.moovpark.moovparkbackend.services.portal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Điền hợp đồng Portal từ hồ sơ nhà đầu tư, và cho biết còn thiếu gì trước khi được ký.
 *
 * <p>Câu chữ nằm ở {@code resources/documents/*_agreement_*.html}, chép bằng máy từ PDF gốc cùng tên;
 * {@code ContractTermsServiceTest} so từng ký tự với PDF đó.</p>
 */
@Service
@RequiredArgsConstructor
public class ContractTermsService {

    private static final Pattern SLOT = Pattern.compile("\\{\\{(\\w+)}}");
    private static final String BLANK = "……………………";

    private final PdfRenderSupport pdf;
    private final ObjectMapper objectMapper;

    @Value("${app.contract.licensor-address-vi:}") private String licensorAddressVi;
    @Value("${app.contract.licensor-address-en:}") private String licensorAddressEn;
    @Value("${app.contract.protected-radius-km:}") private String protectedRadiusKm;

    /**
     * Mô hình trung tâm và phí cấp phép 5 năm (USD) theo chính sách 15/12/2026. Đây là mức ưu đãi áp dụng
     * đến hết năm 2030; sau đó mức thường là 7.500 / 15.000 / 20.000.
     */
    public enum CenterModel {
        RESORT("Moov Island", "5.000"), STANDARD("Moov Nest", "10.000"), FLAGSHIP("Moov Planet", "10.000");

        private final String displayName;
        private final String fee;

        CenterModel(String displayName, String fee) {
            this.displayName = displayName;
            this.fee = fee;
        }

        static CenterModel of(String code) {
            for (CenterModel model : values()) {
                if (model.name().equalsIgnoreCase(code)) return model;
            }
            return null;
        }
    }

    /** Nội dung một bản hợp đồng cụ thể: mẫu nào, ngôn ngữ nào, điền gì. */
    public record Terms(String template, String language, Map<String, String> values) {}

    /**
     * @param missing            trường nhà đầu tư phải bổ sung (tên trường của Investment)
     * @param waitingForMoovPark MoovPark chưa cấu hình giá trị của mình: nhà đầu tư không tự gỡ được
     */
    public record Readiness(boolean ready, List<String> missing, boolean waitingForMoovPark) {}

    /** Toạ độ (points, gốc ở góc trên trái) ngay sau nhãn, trên trang {@code page} tính từ 1. */
    public record Spot(int page, float x, float y, float pageHeight) {}

    /** Bốn dòng của một bên ký. */
    public record SignatureBlock(Spot signature, Spot name, Spot title, Spot date) {}

    public Readiness readiness(Investment i, String locale) {
        // Phong bì còn mở sẽ được ký đúng như đã gửi, dù Portal đang ở ngôn ngữ nào.
        if (envelopeOpen(i) && frozen(i) != null) return new Readiness(true, List.of(), false);
        return readiness(draft(i, locale));
    }

    /** Đã gửi DocuSign và chưa bị từ chối hay huỷ. */
    public static boolean envelopeOpen(Investment i) {
        String status = i.getDocusignStatus();
        return i.getDocusignEnvelopeId() != null && !i.getDocusignEnvelopeId().isBlank()
                && !"declined".equalsIgnoreCase(status) && !"voided".equalsIgnoreCase(status);
    }

    /** Dấu vân tay của bản đang chờ ký: đổi địa chỉ, tên hay ngôn ngữ thì đổi theo. */
    public String version(Investment i, String locale) {
        try {
            byte[] json = objectMapper.writeValueAsString(current(i, locale)).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json));
        } catch (JsonProcessingException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Could not fingerprint the contract", e);
        }
    }

    private Readiness readiness(Terms terms) {
        List<String> missing = new ArrayList<>();
        boolean waiting = false;
        for (var entry : terms.values().entrySet()) {
            if (entry.getValue() != null) continue;
            switch (entry.getKey()) {
                case "licenseeName" -> missing.add("legalEntityName");
                case "representative" -> missing.add("legalRepresentative");
                case "licenseeAddress" -> missing.add("registeredAddress");
                case "centerAddress" -> missing.add("centerAddress");
                case "modelName" -> missing.add("centerModel");
                case "licenseFee" -> { /* đi cùng modelName */ }
                default -> waiting = true;
            }
        }
        return new Readiness(missing.isEmpty() && !waiting, missing, waiting);
    }

    /** Chốt nội dung đem ký và lưu vào hồ sơ. Thiếu giá trị nào thì không cho ký. */
    public Terms freeze(Investment i, String locale) {
        Terms terms = draft(i, locale);
        Readiness readiness = readiness(terms);
        if (!readiness.missing().isEmpty()) {
            throw new BusinessException("The contract is missing: " + String.join(", ", readiness.missing()));
        }
        if (readiness.waitingForMoovPark()) {
            throw new BusinessException("MoovPark has not completed its part of this contract yet");
        }
        try {
            i.setContractTerms(objectMapper.writeValueAsString(terms));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not store the contract terms", e);
        }
        return terms;
    }

    /** Nội dung đã đem ký; null nếu chưa có. */
    public Terms frozen(Investment i) {
        if (i.getContractTerms() == null || i.getContractTerms().isBlank()) return null;
        try {
            return objectMapper.readValue(i.getContractTerms(), Terms.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not read the contract terms", e);
        }
    }

    /** Bản để đọc: đã đem ký thì đúng bản đó, chưa thì bản nháp với chỗ thiếu để chấm. */
    public byte[] preview(Investment i, String locale) {
        return render(current(i, locale));
    }

    private Terms current(Investment i, String locale) {
        Terms sent = frozen(i);
        return sent != null ? sent : draft(i, locale);
    }

    public byte[] render(Terms terms) {
        return toPdf(terms, body(terms));
    }

    /** Văn bản đã điền (HTML), dùng để đối chiếu nội dung giữa hai thời điểm; PDF dựng lại không giống từng byte. */
    public String text(Terms terms) {
        return body(terms);
    }

    /** Chữ ký của một bên trong bản ký tay; trường null thì dòng tương ứng để trống. */
    public record Mark(String imageUri, String signedOn, String name, String title) {}

    /** Bản đã ký tay trên Portal: điền chữ ký vào đúng dòng, {@code note} ghi vết ký ở cuối văn bản. */
    public byte[] renderSigned(Terms terms, Mark licensor, Mark licensee, String note) {
        String body = body(terms);
        body = fill(body, "Chữ ký|Signature", image(licensor), image(licensee));
        body = fill(body, "Ngày ký|Date", escaped(licensor.signedOn()), escaped(licensee.signedOn()));
        // Tên và chức vụ của MoovPark đã in sẵn trong mẫu, chỉ còn dòng của khách để trống.
        body = fill(body, "Họ và tên|Name", escaped(licensee.name()));
        body = fill(body, "Chức vụ|Title", escaped(licensee.title()));
        return toPdf(terms, body + "<p>" + PdfRenderSupport.esc(note) + "</p>");
    }

    private String body(Terms terms) {
        Matcher slots = SLOT.matcher(template(terms.template()));
        return slots.replaceAll(m -> {
            String value = terms.values().get(m.group(1));
            return Matcher.quoteReplacement(PdfRenderSupport.esc(value == null ? BLANK : value));
        });
    }

    private byte[] toPdf(Terms terms, String body) {
        return pdf.toPdf(PAGE.formatted(terms.language(), body), "contract", null);
    }

    /** Lần lượt thay phần gạch trống sau nhãn; giá trị null thì giữ nguyên. */
    private static String fill(String body, String labels, String... values) {
        int[] next = {0};
        return Pattern.compile("((?:" + labels + "):(?:</b>)?) _{5,}").matcher(body).replaceAll(m -> {
            String value = next[0] < values.length ? values[next[0]] : null;
            next[0]++;
            return Matcher.quoteReplacement(value == null ? m.group() : m.group(1) + " " + value);
        });
    }

    private static String image(Mark mark) {
        return mark.imageUri() == null ? null
                : "<img src=\"" + mark.imageUri() + "\" style=\"height: 44pt; vertical-align: middle;\"/>";
    }

    private static String escaped(String value) {
        return value == null ? null : PdfRenderSupport.esc(value);
    }

    /** Vị trí ký: phần tử 0 là MoovPark, phần tử 1 là nhà đầu tư, đúng thứ tự trong hợp đồng. */
    public List<SignatureBlock> signatureBlocks(byte[] contract, String language) {
        boolean vi = "vi".equals(language);
        try (PDDocument doc = PDDocument.load(contract)) {
            List<Spot> signatures = find(doc, vi ? "Chữ ký:" : "Signature:");
            List<Spot> names = find(doc, vi ? "Họ và tên:" : "Name:");
            List<Spot> titles = find(doc, vi ? "Chức vụ:" : "Title:");
            List<Spot> dates = find(doc, vi ? "Ngày ký:" : "Date:");
            if (signatures.size() != 2 || names.size() != 2 || titles.size() != 2 || dates.size() != 2) {
                throw new IllegalStateException("Contract signature lines not found");
            }
            List<SignatureBlock> blocks = new ArrayList<>();
            for (int b = 0; b < 2; b++) {
                blocks.add(new SignatureBlock(signatures.get(b), names.get(b), titles.get(b), dates.get(b)));
            }
            return blocks;
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the contract PDF", e);
        }
    }

    private Terms draft(Investment i, String requestedLocale) {
        String locale = requestedLocale == null ? "" : requestedLocale.trim();
        boolean vi = "vi".equalsIgnoreCase(locale) || (locale.isBlank() && "VN".equalsIgnoreCase(i.getCountry()));
        boolean franchise = "MOOVOS_FRANCHISE".equalsIgnoreCase(i.getProductLine());

        Map<String, String> values = new LinkedHashMap<>();
        // Mẫu cấp phép tiếng Anh ghi sẵn địa chỉ pháp nhân Việt Nam nên không chờ cấu hình.
        if (franchise || vi) values.put("licensorAddress", text(vi ? licensorAddressVi : licensorAddressEn));
        values.put("licenseeName", text(i.getLegalEntityName()));
        values.put("representative", text(i.getLegalRepresentative()));
        values.put("representativeTitle", vi ? "Đại diện pháp luật" : "Authorized Representative");
        values.put("licenseeAddress", text(i.getRegisteredAddress()));
        // Ngày hiệu lực chưa biết lúc gửi ký, nên hợp đồng nêu cách xác định thay vì để trống.
        values.put("effectiveDate", vi ? "ngày bên cuối cùng ký Hợp đồng này" : "the date on which the last Party signs this Agreement");
        if (!franchise) {
            values.put("centerAddress", centerAddress(i));
            values.put("radiusKm", text(protectedRadiusKm));
            CenterModel model = CenterModel.of(i.getCenterModel());
            values.put("modelName", model == null ? null : model.displayName);
            values.put("licenseFee", model == null ? null : "$" + (vi ? model.fee : model.fee.replace('.', ',')));
            values.put("taxCode", orDash(i.getTaxCode()));
            values.put("licenseePhone", orDash(i.getPhone()));
            values.put("licenseeEmail", orDash(i.getEmail()));
            values.put("floorArea", orDash(i.getFloorArea()));
        }
        String language = vi ? "vi" : "en";
        return new Terms((franchise ? "franchise_agreement_" : "licensing_agreement_mpc_") + language, language, values);
    }

    /** Ô không bắt buộc để ký: chưa khai thì in gạch ngang, không chặn hợp đồng. */
    private static String orDash(String value) {
        String clean = text(value);
        return clean == null ? "–" : clean;
    }

    public static String centerAddress(Investment i) {
        String chosen = text(i.getCenterAddress());
        if (chosen != null) return chosen;
        return "HAS_SITE".equalsIgnoreCase(i.getPremisesStatus()) ? text(i.getAddress()) : null;
    }

    /** Đăng ký ghi tạm "TBD" vào các cột bắt buộc; đó không phải dữ liệu để in vào hợp đồng. */
    private static String text(String value) {
        String clean = clean(value);
        return clean == null || clean.isEmpty() || "TBD".equalsIgnoreCase(clean) ? null : clean;
    }

    /** Bỏ ký tự điều khiển (hay lẫn vào khi dán từ Word): XML cấm chúng nên một ký tự cũng làm hỏng cả file PDF. */
    public static String clean(String value) {
        return value == null ? null : value.replaceAll("[\\p{Cntrl}\\p{Cs}\\x{FFFE}\\x{FFFF}]+", " ").trim();
    }

    private String template(String name) {
        try (InputStream in = getClass().getResourceAsStream("/documents/" + name + ".html")) {
            if (in == null) throw new IllegalStateException("Contract template missing: " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load contract template " + name, e);
        }
    }

    /** Các dòng BẮT ĐẦU bằng nhãn, từ trên xuống. Ghép cả dòng vì PDFBox trả từng từ, mà nhãn tiếng Việt có hai từ. */
    private static List<Spot> find(PDDocument doc, String label) throws IOException {
        List<Spot> spots = new ArrayList<>();
        PDFTextStripper stripper = new PDFTextStripper() {
            private final StringBuilder line = new StringBuilder();
            private final List<TextPosition> positions = new ArrayList<>();

            @Override
            protected void writeString(String text, List<TextPosition> chars) {
                if (!line.isEmpty()) line.append(' ');
                line.append(text);
                positions.addAll(chars);
            }

            @Override
            protected void writeLineSeparator() {
                flush();
            }

            @Override
            protected void writePageEnd() {
                flush();
            }

            private void flush() {
                if (line.toString().startsWith(label)) {
                    int glyphs = label.replace(" ", "").length();
                    TextPosition last = null;
                    for (TextPosition p : positions) {
                        if (p.getUnicode().isBlank()) continue;
                        last = p;
                        if (--glyphs == 0) break;
                    }
                    if (last != null) {
                        spots.add(new Spot(getCurrentPageNo(), last.getXDirAdj() + last.getWidthDirAdj(), last.getYDirAdj(),
                                last.getPageHeight()));
                    }
                }
                line.setLength(0);
                positions.clear();
            }
        };
        stripper.setSortByPosition(true);
        stripper.getText(doc);
        return spots;
    }

    /** Khối chữ ký không bị cắt đôi trang: hai bên luôn ký trên cùng một trang. */
    private static final String PAGE = """
            <!DOCTYPE html>
            <html lang="%s"><head><meta charset="UTF-8"/><style>
            @page { size: 612pt 792pt; margin: 60pt 66pt 54pt; @bottom-center { content: counter(page) " / " counter(pages); font-family: 'DejaVu Sans'; font-size: 7.5pt; } }
            body { font-family: 'DejaVu Sans'; font-size: 9pt; line-height: 1.5; color: #000; }
            h1 { font-size: 12pt; text-align: center; margin: 0 0 12pt; }
            h2 { font-size: 10.5pt; margin: 12pt 0 5pt; page-break-after: avoid; }
            p { margin: 0 0 5pt; }
            .li { margin-left: 20pt; text-indent: -10pt; }
            .li:before { content: "• "; }
            .signatures { page-break-inside: avoid; margin-top: 12pt; }
            .party { margin-top: 16pt; }
            .sig { margin: 0 0 9pt; }
            table { width: 100%%; border-collapse: collapse; margin: 4pt 0 8pt; }
            th, td { border: 0.5pt solid #999; padding: 3pt 5pt; vertical-align: top; text-align: left; }
            tr { page-break-inside: avoid; }
            </style></head><body>%s</body></html>
            """;
}
