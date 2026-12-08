package com.moovpark.moovparkbackend.services.crm;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

/**
 * Mã QR của link form để in lên standee, tờ rơi (Phase F). PNG theo kích thước chọn và SVG vector (in khổ lớn không vỡ hạt).
 *
 * <p>WHY không dùng {@code QRCodeServiceImpl}: lớp đó cố định 400 px cho vé tenant và có nhiều test mock nó; ở đây cần cỡ ảnh
 * tuỳ ý và đầu ra SVG, nên giữ riêng để không đổi hợp đồng của vé.</p>
 */
@Component
public class CrmQrRenderer {

    public static final int MIN_SIZE = 128;
    public static final int MAX_SIZE = 2048;
    /** Mức sửa lỗi cao (Q): in ra giấy hay bị xước, nhàu. */
    private static final Map<EncodeHintType, Object> HINTS = Map.of(
            EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.Q, EncodeHintType.MARGIN, 2);

    public byte[] png(String text, int size) {
        int px = clamp(size);
        try {
            BitMatrix matrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, px, px, HINTS);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw new BusinessException("CRM_QR_FAILED", "Không tạo được mã QR");
        }
    }

    /** SVG: mỗi ô đen một hình chữ nhật, gộp theo hàng để file nhỏ. Không có chữ nên không cần escape. */
    public String svg(String text) {
        try {
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, HINTS);
            int w = m.getWidth();
            int h = m.getHeight();
            StringBuilder sb = new StringBuilder();
            sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ").append(w).append(' ').append(h)
                    .append("\" shape-rendering=\"crispEdges\" role=\"img\" aria-label=\"QR code\">")
                    .append("<rect width=\"").append(w).append("\" height=\"").append(h).append("\" fill=\"#fff\"/><path fill=\"#000\" d=\"");
            for (int y = 0; y < h; y++) {
                int x = 0;
                while (x < w) {
                    if (!m.get(x, y)) {
                        x++;
                        continue;
                    }
                    int start = x;
                    while (x < w && m.get(x, y)) x++;
                    sb.append('M').append(start).append(' ').append(y).append('h').append(x - start).append("v1h-").append(x - start).append('z');
                }
            }
            return sb.append("\"/></svg>").toString();
        } catch (WriterException e) {
            throw new BusinessException("CRM_QR_FAILED", "Không tạo được mã QR");
        }
    }

    private static int clamp(int size) {
        return Math.max(MIN_SIZE, Math.min(MAX_SIZE, size));
    }
}
