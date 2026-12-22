package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Sinh "Hợp đồng đã ký" — chính file {@code Master_Licensing_Agreement.pdf} gốc với
 * chữ ký investor + con dấu MoovPark DÁN THẲNG lên trang ký (trang cuối), bằng PDFBox
 * overlay. Xem WHY tổng thể ở đầu commit — không lặp lại ở đây.
 *
 * <p>WHY con dấu vẽ vector thay vì ảnh upload: từng dùng URL ảnh ngoài
 * ({@code app.portal.countersign-seal-url}) — JPG không hỗ trợ kênh alpha, nếu ai
 * export "nền trong suốt" ra .jpg thì vùng trong suốt bị bake thành caro xám THẬT
 * trong pixel (không phải lỗi code, lỗi từ file nguồn). Vẽ vector bằng PDPageContentStream
 * loại bỏ hẳn phụ thuộc file ảnh — không bao giờ vỡ, không cần upload lại.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContractPdfService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String TEMPLATE_PATH = "/documents/Master_Licensing_Agreement.pdf";

    private final ContractTermsService contractTerms;

    /** Cùng base-dir với FileService — nơi countersign/draw lưu ảnh chữ ký admin vẽ tay. */
    @Value("${app.upload.base-dir:wwwroot}")
    private String uploadBaseDir;

    /** Khoảng cách (points) từ cuối nhãn "Signature:"/"Name:"/"Date:" tới nơi dán nội dung. */
    private static final float LABEL_GAP = 3f;

    private static final List<String> SCRIPT_FONTS = List.of("/fonts/NotoSansThai-Regular.ttf", "/fonts/NotoSansSC-Regular.ttf");

    public byte[] renderSignatureCertificate(Investment inv, InvestmentDocumentAcceptance contractDoc, String locale) {
        ContractTermsService.Terms terms = contractTerms.frozen(inv);
        boolean unsigned = inv.getCountersignedAt() == null && (contractDoc == null || contractDoc.getSignatureImage() == null);
        if (terms == null && unsigned) return contractTerms.preview(inv, locale);
        // Hợp đồng ký trước khi có nội dung điền sẵn vẫn dựng trên file gốc: đó là bản khách đã ký.
        return terms == null ? renderOnMasterFile(inv, contractDoc) : renderFilled(inv, contractDoc, terms);
    }

    private byte[] renderFilled(Investment inv, InvestmentDocumentAcceptance contractDoc, ContractTermsService.Terms terms) {
        byte[] contract = contractTerms.render(terms);
        var blocks = contractTerms.signatureBlocks(contract, terms.language());
        try (PDDocument doc = PDDocument.load(contract)) {
            PDFont font = PDType0Font.load(doc, getClass().getResourceAsStream("/fonts/DejaVuSans.ttf"), true);
            var moovpark = blocks.get(0);
            var investor = blocks.get(1);
            try (PDPageContentStream cs = new PDPageContentStream(doc, doc.getPage(investor.signature().page() - 1),
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                if (inv.getCountersignedAt() != null) {
                    stampSealAndDate(cs, doc, font, List.of(anchor(moovpark.signature())), List.of(anchor(moovpark.date())), 0,
                            inv.getCountersignedAt().format(FMT), inv.getCountersignSealUrl());
                }
                if (contractDoc != null && contractDoc.getSignatureImage() != null) {
                    stampInvestorSignature(cs, doc, font, List.of(anchor(investor.signature())), List.of(anchor(investor.name())),
                            List.of(anchor(investor.date())), 0, contractDoc.getSignatureImage(), terms.values().get("representative"),
                            contractDoc.getAcceptedAt() != null ? contractDoc.getAcceptedAt().format(FMT) : "");
                    drawText(cs, doc, font, anchor(investor.title()), terms.values().get("representativeTitle"), 0, 0, 0);
                }
            }
            ByteArrayOutputStream os = new ByteArrayOutputStream();
            doc.save(os);
            return os.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not render executed contract PDF", e);
        }
    }

    private static Anchor anchor(ContractTermsService.Spot spot) {
        return new Anchor(spot.x(), spot.pageHeight() - spot.y());
    }

    private byte[] renderOnMasterFile(Investment inv, InvestmentDocumentAcceptance contractDoc) {
        try (PDDocument doc = PDDocument.load(getClass().getResourceAsStream(TEMPLATE_PATH))) {
            PDFont font = PDType0Font.load(doc, getClass().getResourceAsStream("/fonts/DejaVuSans.ttf"), true);
            int lastPageIndex = doc.getNumberOfPages() - 1;
            PDPage signaturePage = doc.getPage(lastPageIndex);

            List<Anchor> signatureAnchors = findAnchors(doc, lastPageIndex + 1, "Signature:");
            List<Anchor> nameAnchors = findAnchors(doc, lastPageIndex + 1, "Name:");
            List<Anchor> dateAnchors = findAnchors(doc, lastPageIndex + 1, "Date:");

            try (PDPageContentStream cs = new PDPageContentStream(
                    doc, signaturePage, PDPageContentStream.AppendMode.APPEND, true, true)) {

                // ── Khối 1 (index 0) = Licensor/MoovPark — chữ ký vẽ tay (nếu có) hoặc con dấu vector + ngày countersign ──
                if (inv.getCountersignedAt() != null) {
                    stampSealAndDate(cs, doc, font, signatureAnchors, dateAnchors, 0,
                            inv.getCountersignedAt().format(FMT), inv.getCountersignSealUrl());
                }

                // ── Khối 2 (index 1) = Master Licensee/investor — dán chữ ký + tên + ngày ──
                if (contractDoc != null && contractDoc.getSignatureImage() != null) {
                    stampInvestorSignature(cs, doc, font, signatureAnchors, nameAnchors, dateAnchors, 1,
                            contractDoc.getSignatureImage(), inv.getFullName(),
                            contractDoc.getAcceptedAt() != null ? contractDoc.getAcceptedAt().format(FMT) : "");
                }
            }

            ByteArrayOutputStream os = new ByteArrayOutputStream();
            doc.save(os);
            return os.toByteArray();
        } catch (Exception e) {
            log.error("Failed to render executed contract PDF (investment id={})", inv.getId(), e);
            throw new IllegalStateException("Could not render executed contract PDF", e);
        }
    }

    private void stampInvestorSignature(PDPageContentStream cs, PDDocument doc, PDFont font,
                                         List<Anchor> signatureAnchors, List<Anchor> nameAnchors,
                                         List<Anchor> dateAnchors, int blockIndex,
                                         String signatureDataUrl, String fullName, String dateStr) throws IOException {
        if (blockIndex < signatureAnchors.size()) {
            Anchor a = signatureAnchors.get(blockIndex);
            byte[] pngBytes = decodeDataUrl(signatureDataUrl);
            if (pngBytes != null) {
                PDImageXObject img = PDImageXObject.createFromByteArray(doc, pngBytes, "signature");
                float h = 24f;
                float w = h * img.getWidth() / (float) img.getHeight();
                cs.drawImage(img, a.x + LABEL_GAP, a.y - 2, w, h);
            }
        }
        if (fullName != null && !fullName.isBlank() && blockIndex < nameAnchors.size()) {
            drawText(cs, doc, font, nameAnchors.get(blockIndex), fullName, 0, 0, 0);
        }
        if (!dateStr.isBlank() && blockIndex < dateAnchors.size()) {
            drawText(cs, doc, font, dateAnchors.get(blockIndex), dateStr, 0, 0, 0);
        }
    }

    private void stampSealAndDate(PDPageContentStream cs, PDDocument doc, PDFont font,
                                   List<Anchor> signatureAnchors, List<Anchor> dateAnchors,
                                   int blockIndex, String dateStr, String sealUrl) throws IOException {
        if (blockIndex < signatureAnchors.size()) {
            Anchor a = signatureAnchors.get(blockIndex);
            byte[] sealBytes = loadSealBytes(sealUrl);
            if (sealBytes != null) {
                // Admin vẽ tay (AdminSignatureModal) → PNG nền trong suốt thật, dán y hệt cách
                // dán chữ ký investor (stampInvestorSignature) thay vì con dấu vector cố định.
                PDImageXObject img = PDImageXObject.createFromByteArray(doc, sealBytes, "seal");
                float h = 24f;
                float w = h * img.getWidth() / (float) img.getHeight();
                cs.drawImage(img, a.x + LABEL_GAP, a.y - 2, w, h);
            } else {
                drawSeal(cs, font, a);
            }
        }
        if (blockIndex < dateAnchors.size()) {
            drawText(cs, doc, font, dateAnchors.get(blockIndex), dateStr, 0, 0, 0);
        }
    }

    /**
     * Đọc file ảnh chữ ký admin từ disk (path tương đối FileService trả, vd
     * "/investor/seals/xxx.png"). Trả null nếu không có sealUrl hoặc file không tồn tại
     * (vd countersign kiểu cũ dùng con dấu vector, hoặc property preset trỏ URL ngoài) —
     * để caller fallback về con dấu vector, không làm vỡ cả PDF.
     */
    private byte[] loadSealBytes(String sealUrl) {
        if (sealUrl == null || sealUrl.isBlank()) return null;
        if (sealUrl.startsWith("http://") || sealUrl.startsWith("https://")) return null;
        try {
            String rel = sealUrl.startsWith("/") ? sealUrl.substring(1) : sealUrl;
            Path p = Paths.get(uploadBaseDir, rel).toAbsolutePath().normalize();
            if (!Files.exists(p)) {
                log.warn("Seal image not found for countersign render: {}", p);
                return null;
            }
            return Files.readAllBytes(p);
        } catch (Exception e) {
            log.warn("Cannot load seal image [{}]: {}", sealUrl, e.getMessage());
            return null;
        }
    }

    /** Con dấu tròn đỏ vẽ vector — không phụ thuộc ảnh upload, luôn nét, luôn nền trong suốt thật. */
    private void drawSeal(PDPageContentStream cs, PDFont font, Anchor a) throws IOException {
        float r = 17f;
        float cx = a.x + LABEL_GAP + r + 4f;
        float cy = a.y + 6f;

        cs.setStrokingColor(196, 30, 40);
        cs.setLineWidth(1.3f);
        drawCircle(cs, cx, cy, r);
        drawCircle(cs, cx, cy, r - 3.5f);

        cs.setNonStrokingColor(196, 30, 40);
        drawCenteredText(cs, font, "MOOVPARK", cx, cy + 3.5f, 5.2f);
        drawCenteredText(cs, font, "DA KY DIEN TU", cx, cy - 5.5f, 3.6f);
        cs.setNonStrokingColor(0, 0, 0); // reset — text sau (ngày countersign) phải là màu đen mặc định
    }

    private void drawCircle(PDPageContentStream cs, float cx, float cy, float r) throws IOException {
        int segments = 48;
        cs.moveTo(cx + r, cy);
        for (int i = 1; i <= segments; i++) {
            double angle = 2 * Math.PI * i / segments;
            cs.lineTo(cx + (float) (r * Math.cos(angle)), cy + (float) (r * Math.sin(angle)));
        }
        cs.stroke();
    }

    private void drawCenteredText(PDPageContentStream cs, PDFont font, String text, float cx, float y, float size)
            throws IOException {
        float width = font.getStringWidth(text) / 1000f * size;
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(cx - width / 2f, y);
        cs.showText(text);
        cs.endText();
    }

    private void drawText(PDPageContentStream cs, PDDocument doc, PDFont font, Anchor a, String text, int r, int g, int b)
            throws IOException {
        cs.setNonStrokingColor(r, g, b);
        cs.beginText();
        cs.newLineAtOffset(a.x + LABEL_GAP, a.y);
        List<PDFont> fonts = new ArrayList<>(List.of(font));
        for (int cp : text.codePoints().toArray()) {
            String glyph = Character.toString(cp);
            PDFont chosen = fontFor(doc, fonts, glyph);
            cs.setFont(chosen != null ? chosen : font, 10f);
            cs.showText(chosen != null ? glyph : "?");
        }
        cs.endText();
    }

    /** Tên khách có thể là chữ Thái hoặc chữ Hán, DejaVu không có. Font phụ chỉ nạp khi cần. */
    private PDFont fontFor(PDDocument doc, List<PDFont> fonts, String glyph) throws IOException {
        for (int n = 0; n <= SCRIPT_FONTS.size(); n++) {
            if (n == fonts.size()) {
                fonts.add(PDType0Font.load(doc, getClass().getResourceAsStream(SCRIPT_FONTS.get(n - 1)), true));
            }
            try {
                fonts.get(n).encode(glyph);
                return fonts.get(n);
            } catch (IllegalArgumentException missingGlyph) {
                // thử font tiếp theo
            }
        }
        return null;
    }

    /** Ảnh chữ ký investor lưu dạng data URL ("data:image/png;base64,..."). */
    private byte[] decodeDataUrl(String dataUrl) {
        if (dataUrl == null || dataUrl.isBlank()) return null;
        int comma = dataUrl.indexOf(',');
        String b64 = comma >= 0 ? dataUrl.substring(comma + 1) : dataUrl;
        try {
            return Base64.getDecoder().decode(b64);
        } catch (IllegalArgumentException e) {
            log.warn("Cannot decode signature data URL: {}", e.getMessage());
            return null;
        }
    }

    private record Anchor(float x, float y) {}

    /**
     * Tìm toạ độ NGAY SAU {@code label} (không phải đầu label) của mọi dòng chứa nó
     * trên 1 trang — lấy TextPosition tại index {@code indexOf(label) + label.length()}
     * trong cùng textPositions list, nên luôn đúng dù font/kích thước nhãn đổi.
     * Thứ tự trả về = thứ tự đọc trên trang (top → bottom) → index 0 luôn là khối
     * Licensor, index 1 luôn là khối Licensee (đúng thứ tự "IN WITNESS WHEREOF" trong
     * file gốc). getYDirAdj() trả y tăng dần từ ĐỈNH trang (top-down); PDPageContentStream
     * vẽ theo hệ toạ độ đáy trang (bottom-up) nên phải lấy pageHeight trừ đi.
     */
    private List<Anchor> findAnchors(PDDocument doc, int pageNumber, String label) throws IOException {
        List<Anchor> anchors = new ArrayList<>();
        PDRectangle box = doc.getPage(pageNumber - 1).getMediaBox();
        PDFTextStripper stripper = new PDFTextStripper() {
            @Override
            protected void writeString(String string, List<TextPosition> textPositions) throws IOException {
                int idx = string.indexOf(label);
                if (idx >= 0 && !textPositions.isEmpty()) {
                    int afterLabel = Math.min(idx + label.length(), textPositions.size() - 1);
                    TextPosition tp = textPositions.get(afterLabel);
                    anchors.add(new Anchor(tp.getXDirAdj(), box.getHeight() - tp.getYDirAdj()));
                }
                super.writeString(string, textPositions);
            }
        };
        stripper.setStartPage(pageNumber);
        stripper.setEndPage(pageNumber);
        stripper.getText(doc);
        return anchors;
    }
}
