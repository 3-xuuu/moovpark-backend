package com.moovpark.moovparkbackend.services.impl;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Biểu đồ radar (mạng nhện) dạng ảnh PNG cho PDF học bạ.
 *
 * <p>Nhãn trục vẽ NGAY TRÊN biểu đồ bằng các font nhúng trong ứng dụng (DejaVu cho Latin / Việt / Ả Rập, Noto cho Thái và Hán) —
 * không dùng font hệ điều hành vì container không có. Mỗi nhãn chọn font đầu tiên hiển thị được đủ ký tự; không font nào hiển thị
 * được (hoặc không nạp được font) thì vẽ số thứ tự trục (1…n) khớp cột "#" của bảng bên dưới, biểu đồ vẫn dùng được.</p>
 *
 * <p>Vẽ ở độ phân giải gấp {@value #SCALE} lần kích thước hiển thị ({@link #WIDTH} × {@link #HEIGHT} px CSS) để nét khi in.</p>
 */
final class ChartImages {

    static {
        System.setProperty("java.awt.headless", "true");
    }

    /** Kích thước HIỂN THỊ (px CSS) của ảnh trong PDF; ảnh thật lớn gấp {@link #SCALE} lần. */
    static final int WIDTH = 600;
    static final int HEIGHT = 360;
    private static final int SCALE = 2;

    static final Color CURRENT_FALLBACK = new Color(0x1d3a8a);
    static final Color PREVIOUS = new Color(0x9ca3af);
    static final Color AVERAGE = new Color(0xf59e0b);
    private static final Color GRID = new Color(0xe5e7eb);
    private static final Color AXIS = new Color(0xd1d5db);
    private static final Color TEXT = new Color(0x374151);
    private static final Color MUTED = new Color(0x9ca3af);

    private static final float LABEL_SIZE = 12.5f;
    private static final float RING_LABEL_SIZE = 9.5f;
    /** Bề rộng tối đa của một dòng nhãn (px CSS); dài hơn thì xuống dòng, tối đa 2 dòng rồi cắt bằng "…". */
    private static final double LABEL_MAX_WIDTH = 140;
    private static final String[] FONT_FILES = {"DejaVuSans.ttf", "NotoSansThai-Regular.ttf", "NotoSansSC-Regular.ttf"};

    private ChartImages() {}

    /** Các font nhúng, theo thứ tự thử. Rỗng nếu không nạp được cái nào. */
    private static final class Fonts {
        static final List<Font> ALL = load();

        private static List<Font> load() {
            List<Font> fonts = new ArrayList<>();
            for (String file : FONT_FILES) {
                try (InputStream in = ChartImages.class.getResourceAsStream("/fonts/" + file)) {
                    if (in != null) fonts.add(Font.createFont(Font.TRUETYPE_FONT, in));
                } catch (Exception | LinkageError ex) {
                    // Bỏ font này; nhãn dùng font khác hoặc số thứ tự.
                }
            }
            return fonts;
        }
    }

    /**
     * Radar các trục 0–1. Cần ít nhất 3 trục; ít hơn thì trả null (người gọi bỏ ảnh, chỉ còn bảng).
     *
     * @param previous      cùng độ dài {@code current} hoặc null; phần tử null = trục đó không có số kỳ trước
     * @param classAverage  như {@code previous}
     * @param labels        tên các trục (cùng độ dài {@code current}) hoặc null; phần tử null / rỗng → vẽ số thứ tự
     */
    static byte[] radarPng(List<Double> current, List<Double> previous, List<Double> classAverage, Color primary, List<String> labels) {
        int n = current.size();
        if (n < 3) return null;
        Color main = primary == null ? CURRENT_FALLBACK : primary;
        BufferedImage image = new BufferedImage(WIDTH * SCALE, HEIGHT * SCALE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.scale(SCALE, SCALE);   // từ đây vẽ theo px CSS

            double cx = WIDTH / 2.0;
            double cy = HEIGHT / 2.0;
            double radius = HEIGHT * 0.33;

            // Vòng lưới 20% … 100% (vòng ngoài đậm hơn) và các trục.
            for (int ring = 1; ring <= 5; ring++) {
                g.setStroke(new BasicStroke(ring == 5 ? 1.2f : 0.8f));
                g.setColor(ring == 5 ? AXIS : GRID);
                g.draw(polygon(cx, cy, radius * ring / 5.0, uniform(n, 1.0)));
            }
            g.setStroke(new BasicStroke(0.8f));
            g.setColor(AXIS);
            for (int i = 0; i < n; i++) {
                double[] p = point(cx, cy, radius, i, n, 1.0);
                g.draw(new java.awt.geom.Line2D.Double(cx, cy, p[0], p[1]));
            }

            // Thứ tự vẽ: trung bình lớp, kỳ trước, kỳ này (kỳ này nằm trên cùng).
            drawSeries(g, cx, cy, radius, classAverage, AVERAGE, true);
            drawSeries(g, cx, cy, radius, previous, PREVIOUS, true);
            drawSeries(g, cx, cy, radius, current, main, false);

            drawRingLabels(g, cx, cy, radius);
            drawAxisLabels(g, cx, cy, radius, n, labels);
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

    static String dataUri(byte[] png) {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(png);
    }

    // ───────────────────────── chữ ─────────────────────────

    /** Font đầu tiên hiển thị được toàn bộ {@code text}; null nếu không có. */
    private static Font fontFor(String text, float size) {
        for (Font font : Fonts.ALL) {
            if (font.canDisplayUpTo(text) == -1) return font.deriveFont(size);
        }
        return null;
    }

    /** Nhãn 50% và 100% dọc trục 1: cho biết thang của vòng lưới. */
    private static void drawRingLabels(Graphics2D g, double cx, double cy, double radius) {
        if (Fonts.ALL.isEmpty()) return;
        try {
            Font font = Fonts.ALL.get(0).deriveFont(RING_LABEL_SIZE);
            g.setColor(MUTED);
            FontRenderContext frc = g.getFontRenderContext();
            for (double fraction : new double[]{0.5, 1.0}) {
                String text = Math.round(fraction * 100) + "%";
                new TextLayout(text, font, frc).draw(g, (float) (cx + 4), (float) (cy - radius * fraction - 2));
            }
        } catch (Exception | LinkageError ex) {
            // Không có nhãn vòng thì thôi, biểu đồ vẫn đọc được.
        }
    }

    /** Tên (hoặc số thứ tự) ở đầu mỗi trục; căn trái / phải / giữa theo hướng của trục. */
    private static void drawAxisLabels(Graphics2D g, double cx, double cy, double radius, int n, List<String> labels) {
        for (int i = 0; i < n; i++) {
            String raw = labels == null || i >= labels.size() || labels.get(i) == null ? "" : labels.get(i).strip();
            double angle = -Math.PI / 2 + 2 * Math.PI * i / n;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double[] anchor = {cx + cos * (radius + 12), cy + sin * (radius + 12)};
            List<TextLayout> lines = List.of();
            try {
                lines = layoutLabel(g, raw.isEmpty() ? String.valueOf(i + 1) : raw, i + 1);
            } catch (Exception | LinkageError ex) {
                // Rơi xuống: không vẽ nhãn trục này.
            }
            if (lines.isEmpty()) continue;
            try {
                g.setColor(TEXT);
                double lineHeight = lines.get(0).getAscent() + lines.get(0).getDescent() + 1;
                double blockHeight = lineHeight * lines.size();
                // Trục hướng lên: khối chữ nằm phía trên điểm neo; hướng xuống: phía dưới; hai bên: giữa theo chiều dọc.
                double top = sin < -0.5 ? anchor[1] - blockHeight : sin > 0.5 ? anchor[1] : anchor[1] - blockHeight / 2;
                double y = top;
                for (TextLayout line : lines) {
                    double width = line.getAdvance();
                    double x = Math.abs(cos) < 0.25 ? anchor[0] - width / 2 : cos > 0 ? anchor[0] : anchor[0] - width;
                    line.draw(g, (float) x, (float) (y + line.getAscent()));
                    y += lineHeight;
                }
            } catch (Exception | LinkageError ex) {
                // Bỏ nhãn trục này.
            }
        }
    }

    /**
     * Xuống dòng nhãn theo bề rộng (tối đa 2 dòng, dư thì "…"). Không font nào hiển thị được nhãn → dùng số thứ tự của trục.
     * TextLayout lo ghép nét và chiều chữ (Ả Rập, Thái) nên không cần xử lý riêng.
     */
    private static List<TextLayout> layoutLabel(Graphics2D g, String text, int fallbackNumber) {
        Font font = fontFor(text, LABEL_SIZE);
        if (font == null) {
            Font digits = fontFor(String.valueOf(fallbackNumber), LABEL_SIZE);
            if (digits == null) return List.of();
            return List.of(new TextLayout(String.valueOf(fallbackNumber), digits, g.getFontRenderContext()));
        }
        FontRenderContext frc = g.getFontRenderContext();
        List<String> pieces = wrap(text, font, frc);
        List<TextLayout> out = new ArrayList<>();
        for (String piece : pieces) out.add(new TextLayout(piece, font, frc));
        return out;
    }

    /** Cắt {@code text} thành tối đa hai dòng không rộng hơn {@link #LABEL_MAX_WIDTH}; chữ không có dấu cách (Hán, Thái) cắt theo ký tự. */
    private static List<String> wrap(String text, Font font, FontRenderContext frc) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int[] cps = text.codePoints().toArray();
        int i = 0;
        while (i < cps.length) {
            // Một "từ" = tới dấu cách kế tiếp (gồm cả dấu cách đó); từ quá dài tự bị cắt theo ký tự bên dưới.
            int end = i;
            while (end < cps.length && cps[end] != ' ') end++;
            if (end < cps.length) end++;
            String word = new String(cps, i, end - i);
            if (width(current + word, font, frc) <= LABEL_MAX_WIDTH) {
                current.append(word);
            } else if (current.length() == 0) {
                // Từ đơn lẻ dài hơn một dòng: lấy từng ký tự cho tới khi đầy dòng.
                int j = i;
                StringBuilder chunk = new StringBuilder();
                while (j < end) {
                    int cp = cps[j];
                    if (chunk.length() > 0 && width(chunk + new String(Character.toChars(cp)), font, frc) > LABEL_MAX_WIDTH) break;
                    chunk.appendCodePoint(cp);
                    j++;
                }
                lines.add(chunk.toString().strip());
                i = j;
                continue;
            } else {
                lines.add(current.toString().strip());
                current = new StringBuilder();
                continue;
            }
            i = end;
        }
        if (current.length() > 0) lines.add(current.toString().strip());
        if (lines.size() <= 2) return lines;
        // Quá hai dòng: giữ hai dòng đầu, dòng hai kết thúc bằng "…" (vẫn trong bề rộng cho phép).
        String second = lines.get(1);
        while (second.length() > 1 && width(second + "…", font, frc) > LABEL_MAX_WIDTH) second = second.substring(0, second.length() - 1);
        return List.of(lines.get(0), second.strip() + "…");
    }

    private static double width(String text, Font font, FontRenderContext frc) {
        return text.isEmpty() ? 0 : new TextLayout(text, font, frc).getAdvance();
    }

    // ───────────────────────── hình ─────────────────────────

    private static void drawSeries(Graphics2D g, double cx, double cy, double radius, List<Double> values, Color color, boolean dashed) {
        if (values == null || values.stream().noneMatch(v -> v != null)) return;
        int n = values.size();
        double[] filled = new double[n];
        for (int i = 0; i < n; i++) filled[i] = values.get(i) == null ? 0 : clamp(values.get(i));
        Path2D shape = polygon(cx, cy, radius, filled);
        if (!dashed) {
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 55));
            g.fill(shape);
        }
        g.setColor(color);
        g.setStroke(dashed
                ? new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{5f, 3.5f}, 0f)
                : new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
        if (!dashed) {
            for (int i = 0; i < n; i++) {
                double[] p = point(cx, cy, radius, i, n, filled[i]);
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Double(p[0] - 4, p[1] - 4, 8, 8));
                g.setColor(color);
                g.fill(new Ellipse2D.Double(p[0] - 2.8, p[1] - 2.8, 5.6, 5.6));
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
