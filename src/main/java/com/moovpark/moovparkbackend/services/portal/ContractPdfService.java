package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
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
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Sinh "Hợp đồng đã ký" — KHÔNG còn là 1 trang chứng nhận rời, mà là chính file
 * {@code Master_Licensing_Agreement.pdf} gốc với chữ ký investor + con dấu MoovPark
 * DÁN THẲNG lên trang ký (trang cuối), bằng PDFBox overlay.
 *
 * <p>WHY overlay thay vì render lại toàn bộ text hợp đồng bằng HTML: nội dung pháp lý
 * (điều khoản, phí, luật áp dụng...) phải giữ NGUYÊN VĂN bản gốc — render lại bằng HTML
 * có rủi ro lệch câu chữ. Overlay giữ file gốc bất biến, chỉ "dán" thêm vài phần tử lên
 * trên (ảnh chữ ký, tên, ngày) — pattern chuẩn cho digital-sign trên PDF có sẵn.</p>
 *
 * <p>WHY tìm toạ độ bằng tìm-chữ (PDFTextStripper) thay vì toạ độ cứng: nếu file hợp
 * đồng gốc đổi (khác margin/font một chút) toạ độ cứng sẽ lệch âm thầm. Tìm theo nhãn
 * "Signature:"/"Name:"/"Date:" tự bám theo layout thật của trang ký — miễn nhãn không
 * đổi tên. Trang ký có 2 khối: khối 1 = Licensor (MoovPark, Name/Title đã in sẵn "Long
 * Pham/Founder & CEO" trong template — chỉ cần dán chữ ký+ngày), khối 2 = Master
 * Licensee (investor — dán chữ ký+tên+ngày, cả 3 dòng đều trống trong template).</p>
 */
@Slf4j
@Service
public class ContractPdfService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String TEMPLATE_PATH = "/documents/Master_Licensing_Agreement.pdf";

    /** Khoảng cách (points) từ cuối nhãn "Signature:"/"Name:"/"Date:" tới nơi bắt đầu dán nội dung. */
    private static final float LABEL_GAP = 8f;

    public byte[] renderSignatureCertificate(Investment inv, InvestmentDocumentAcceptance contractDoc) {
        try (PDDocument doc = PDDocument.load(getClass().getResourceAsStream(TEMPLATE_PATH))) {
            PDFont font = PDType0Font.load(doc, getClass().getResourceAsStream("/fonts/DejaVuSans.ttf"), true);
            int lastPageIndex = doc.getNumberOfPages() - 1;
            PDPage signaturePage = doc.getPage(lastPageIndex);

            List<Anchor> signatureAnchors = findAnchors(doc, lastPageIndex + 1, "Signature:");
            List<Anchor> nameAnchors = findAnchors(doc, lastPageIndex + 1, "Name:");
            List<Anchor> dateAnchors = findAnchors(doc, lastPageIndex + 1, "Date:");

            try (PDPageContentStream cs = new PDPageContentStream(
                    doc, signaturePage, PDPageContentStream.AppendMode.APPEND, true, true)) {

                // ── Khối 1 (index 0) = Licensor/MoovPark — chỉ dán chữ ký + ngày countersign ──
                if (inv.getCountersignedAt() != null) {
                    stampSealAndDate(cs, doc, font, signatureAnchors, dateAnchors, 0,
                            inv.getCountersignSealUrl(), inv.getCountersignedAt().format(FMT));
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
                float h = 26f;
                float w = h * img.getWidth() / (float) img.getHeight();
                cs.drawImage(img, a.x + LABEL_GAP, a.y - 4, w, h);
            }
        }
        if (fullName != null && !fullName.isBlank() && blockIndex < nameAnchors.size()) {
            drawText(cs, font, nameAnchors.get(blockIndex), fullName);
        }
        if (!dateStr.isBlank() && blockIndex < dateAnchors.size()) {
            drawText(cs, font, dateAnchors.get(blockIndex), dateStr);
        }
    }

    private void stampSealAndDate(PDPageContentStream cs, PDDocument doc, PDFont font,
                                   List<Anchor> signatureAnchors, List<Anchor> dateAnchors, int blockIndex,
                                   String sealUrl, String dateStr) throws IOException {
        if (blockIndex < signatureAnchors.size() && sealUrl != null && !sealUrl.isBlank()) {
            byte[] sealBytes = fetchRemoteImage(sealUrl);
            if (sealBytes != null) {
                Anchor a = signatureAnchors.get(blockIndex);
                PDImageXObject img = PDImageXObject.createFromByteArray(doc, sealBytes, "seal");
                float h = 40f;
                float w = h * img.getWidth() / (float) img.getHeight();
                cs.drawImage(img, a.x + LABEL_GAP, a.y - 10, w, h);
            }
        }
        if (blockIndex < dateAnchors.size()) {
            drawText(cs, font, dateAnchors.get(blockIndex), dateStr);
        }
    }

    private void drawText(PDPageContentStream cs, PDFont font, Anchor a, String text) throws IOException {
        cs.beginText();
        cs.setFont(font, 10f);
        cs.newLineAtOffset(a.x + LABEL_GAP, a.y);
        cs.showText(text);
        cs.endText();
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

    /** Con dấu MoovPark lưu URL tuyệt đối (GCS) — khác {@code resolveImageSrc} (path tương đối local). */
    private byte[] fetchRemoteImage(String url) {
        try (InputStream in = URI.create(url).toURL().openStream()) {
            return in.readAllBytes();
        } catch (Exception e) {
            log.warn("Cannot fetch seal image [{}]: {}", url, e.getMessage());
            return null;
        }
    }

    private record Anchor(float x, float y) {}

    /**
     * Tìm toạ độ (góc trái, baseline) của mọi dòng chứa {@code label} trên 1 trang.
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
                if (string.contains(label) && !textPositions.isEmpty()) {
                    TextPosition tp = textPositions.get(0);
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
