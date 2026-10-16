package com.moovpark.moovparkbackend.services.impl;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;

/**
 * Biểu đồ radar dạng ảnh PNG cho PDF học bạ. Cố ý KHÔNG vẽ nhãn chữ của trục: Java2D không có sẵn font Việt / Ả Rập / Hán / Thái
 * trong container, và ghép nét chữ là việc của bộ dựng PDF. Nhãn các trục nằm ở bảng chú giải bên cạnh, theo đúng thứ tự trục
 * (theo chiều kim đồng hồ, trục 1 ở đỉnh).
 *
 * <p>Chỉ vẽ SỐ THỨ TỰ trục (1…n) quanh biểu đồ để đối chiếu với cột "#" của bảng — chữ số có trong mọi font nên không vướng vấn đề
 * trên. Font dùng DejaVu nhúng trong ứng dụng (không phụ thuộc font hệ điều hành); nếu không nạp được thì bỏ số, biểu đồ vẫn vẽ.</p>
 */
final class ChartImages {

    static {
        System.setProperty("java.awt.headless", "true");
    }

    static final Color CURRENT_FALLBACK = new Color(0x1d3a8a);
    static final Color PREVIOUS = new Color(0x9ca3af);
    static final Color AVERAGE = new Color(0xf59e0b);

    private ChartImages() {}

    /** Font số thứ tự trục; null nếu không nạp được (khi đó biểu đồ không có số, vẫn dùng được với chấm đánh dấu ở đỉnh). */
    private static final Font LABEL_FONT = loadLabelFont();

    private static Font loadLabelFont() {
        try (java.io.InputStream in = ChartImages.class.getResourceAsStream("/fonts/DejaVuSans-Bold.ttf")) {
            if (in == null) return null;
            return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(Font.BOLD, 15f);
        } catch (Exception | LinkageError ex) {
            return null;
        }
    }

    /**
     * Radar các trục 0–1. Cần ít nhất 3 trục; ít hơn thì trả null (người gọi dùng thanh ngang thay thế).
     *
     * @param previous      cùng độ dài {@code current} hoặc null; phần tử null = trục đó không có số kỳ trước
     * @param classAverage  như {@code previous}
     */
    static byte[] radarPng(List<Double> current, List<Double> previous, List<Double> classAverage, Color primary, int size) {
        int n = current.size();
        if (n < 3) return null;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            double cx = size / 2.0;
            double cy = size / 2.0;
            // Chừa lề ngoài vòng lưới để đặt số thứ tự trục.
            double radius = size * 0.36;

            g.setColor(Color.WHITE);
            g.fillRect(0, 0, size, size);

            // Vòng lưới 20% … 100% và các trục.
            g.setStroke(new BasicStroke(1f));
            g.setColor(new Color(0xe5e7eb));
            for (int ring = 1; ring <= 5; ring++) {
                g.draw(polygon(cx, cy, radius * ring / 5.0, uniform(n, 1.0)));
            }
            g.setColor(new Color(0xd1d5db));
            for (int i = 0; i < n; i++) {
                double[] p = point(cx, cy, radius, i, n, 1.0);
                g.drawLine((int) Math.round(cx), (int) Math.round(cy), (int) Math.round(p[0]), (int) Math.round(p[1]));
            }

            // Thứ tự vẽ: trung bình lớp, kỳ trước, kỳ này (kỳ này nằm trên cùng).
            drawSeries(g, cx, cy, radius, classAverage, AVERAGE, true);
            drawSeries(g, cx, cy, radius, previous, PREVIOUS, true);
            drawSeries(g, cx, cy, radius, current, primary == null ? CURRENT_FALLBACK : primary, false);

            if (!drawAxisNumbers(g, cx, cy, radius, n)) {
                // Không có số (font không nạp được): chấm đánh dấu trục 1 ở đỉnh để người đọc vẫn biết thứ tự.
                double[] top = point(cx, cy, radius * 1.1, 0, n, 1.0);
                g.setColor(primary == null ? CURRENT_FALLBACK : primary);
                g.fill(new java.awt.geom.Ellipse2D.Double(top[0] - 4, top[1] - 4, 8, 8));
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not encode the radar chart", ex);
        }
    }

    /** Số 1…n ở đầu mỗi trục, căn giữa quanh điểm đặt. @return false nếu không vẽ được (thiếu font). */
    private static boolean drawAxisNumbers(Graphics2D g, double cx, double cy, double radius, int n) {
        if (LABEL_FONT == null) return false;
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(LABEL_FONT);
            g.setColor(new Color(0x374151));
            FontMetrics metrics = g.getFontMetrics();
            for (int i = 0; i < n; i++) {
                double[] p = point(cx, cy, radius, i, n, 1.2);
                String text = String.valueOf(i + 1);
                g.drawString(text, (float) (p[0] - metrics.stringWidth(text) / 2.0), (float) (p[1] + (metrics.getAscent() - metrics.getDescent()) / 2.0));
            }
            return true;
        } catch (Exception | LinkageError ex) {
            return false;
        }
    }

    static String dataUri(byte[] png) {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(png);
    }

    private static void drawSeries(Graphics2D g, double cx, double cy, double radius, List<Double> values, Color color, boolean dashed) {
        if (values == null || values.stream().noneMatch(v -> v != null)) return;
        int n = values.size();
        double[] filled = new double[n];
        for (int i = 0; i < n; i++) filled[i] = values.get(i) == null ? 0 : clamp(values.get(i));
        Path2D shape = polygon(cx, cy, radius, filled);
        if (!dashed) {
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 60));
            g.fill(shape);
        }
        g.setColor(color);
        g.setStroke(dashed
                ? new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{6f, 4f}, 0f)
                : new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
        if (!dashed) {
            for (int i = 0; i < n; i++) {
                double[] p = point(cx, cy, radius, i, n, filled[i]);
                g.fill(new java.awt.geom.Ellipse2D.Double(p[0] - 3, p[1] - 3, 6, 6));
            }
        }
    }

    private static Path2D polygon(double cx, double cy, double radius, double[] fractions) {
        Path2D path = new Path2D.Double();
        int n = fractions.length;
        for (int i = 0; i < n; i++) {
            double[] p = point(cx, cy, radius, i, n, fractions[i]);
            if (i == 0) path.moveTo(p[0], p[1]);
            else path.lineTo(p[0], p[1]);
        }
        path.closePath();
        return path;
    }

    /** Trục {@code i} trong {@code n} trục, bắt đầu ở đỉnh, theo chiều kim đồng hồ. */
    private static double[] point(double cx, double cy, double radius, int i, int n, double fraction) {
        double angle = -Math.PI / 2 + 2 * Math.PI * i / n;
        return new double[]{cx + Math.cos(angle) * radius * fraction, cy + Math.sin(angle) * radius * fraction};
    }

    private static double[] uniform(int n, double value) {
        double[] out = new double[n];
        java.util.Arrays.fill(out, value);
        return out;
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
