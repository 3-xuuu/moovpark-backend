package com.moovpark.moovparkbackend.assessment;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Nét ký tay do người ký vẽ trong khung ký: các nét (mỗi nét = dãy điểm {@code [x, y]}) trên khung {@code width × height}.
 *
 * <p>WHY nhận toạ độ nét thay vì ảnh PNG từ client: một định dạng chung cho web (canvas) và app (không có canvas), và máy chủ
 * tự dựng ảnh nên không thể nhét tệp lạ vào học bạ — chỉ có thể là nét vẽ nằm trong giới hạn bên dưới. Ảnh dựng ra được lưu
 * trong chuỗi chữ ký của revision, nên nằm trong dấu vân tay SHA-256 của bản phát hành.</p>
 */
public record SignatureInk(int width, int height, List<List<double[]>> strokes) {

    private static final int MIN_W = 100, MAX_W = 1200, MIN_H = 40, MAX_H = 600;
    private static final int MAX_STROKES = 80, MAX_POINTS = 8000;
    /** Ảnh dựng ở 2× để chữ ký không vỡ khi in; nền trong suốt để đặt lên ô ký có màu. */
    private static final int SCALE = 2;

    /** Kiểm tra giới hạn rồi dựng PNG nền trong suốt, trả về data URI. Ném {@link BusinessException} nếu dữ liệu không hợp lệ. */
    public String toPngDataUri() {
        validate();
        BufferedImage image = new BufferedImage(width * SCALE, height * SCALE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setColor(new Color(0x0f172a));
            g.setStroke(new BasicStroke(2.2f * SCALE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (List<double[]> stroke : strokes) {
                double[] first = stroke.get(0);
                if (stroke.size() == 1) {
                    // Một chấm (bấm không rê): vẽ đoạn dài 0 với đầu tròn.
                    g.draw(new Path2D.Double() {{ moveTo(first[0] * SCALE, first[1] * SCALE); lineTo(first[0] * SCALE + 0.01, first[1] * SCALE); }});
                    continue;
                }
                Path2D.Double path = new Path2D.Double();
                path.moveTo(first[0] * SCALE, first[1] * SCALE);
                for (int i = 1; i < stroke.size(); i++) path.lineTo(stroke.get(i)[0] * SCALE, stroke.get(i)[1] * SCALE);
                g.draw(path);
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot render the signature.", ex);
        }
    }

    private void validate() {
        if (width < MIN_W || width > MAX_W || height < MIN_H || height > MAX_H) {
            throw invalid("The signature canvas size is out of range.");
        }
        if (strokes == null || strokes.isEmpty() || strokes.size() > MAX_STROKES) {
            throw invalid("Draw your signature before signing.");
        }
        int points = 0;
        for (List<double[]> stroke : strokes) {
            if (stroke == null || stroke.isEmpty()) throw invalid("The signature contains an empty stroke.");
            for (double[] p : stroke) {
                points++;
                if (p == null || p.length != 2 || !Double.isFinite(p[0]) || !Double.isFinite(p[1])
                        || p[0] < -5 || p[0] > width + 5 || p[1] < -5 || p[1] > height + 5) {
                    throw invalid("The signature contains an invalid point.");
                }
            }
            if (points > MAX_POINTS) throw invalid("The signature is too complex.");
        }
    }

    private static BusinessException invalid(String message) {
        return new BusinessException("INVALID_SIGNATURE", message);
    }
}
