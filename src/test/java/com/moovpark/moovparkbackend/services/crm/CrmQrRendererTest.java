package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mã QR của link form (Phase F1c). */
class CrmQrRendererTest {

    private final CrmQrRenderer qr = new CrmQrRenderer();

    @Test
    @DisplayName("PNG đúng kích thước chọn, kẹp trong khoảng 128-2048, và là ảnh PNG đọc được")
    void pngSizeIsClamped() throws Exception {
        byte[] png = qr.png("https://moovpark.com/f/hoi-thao", 512);
        assertEquals((byte) 0x89, png[0]);
        assertEquals('P', png[1]);
        var image = ImageIO.read(new ByteArrayInputStream(png));
        assertEquals(512, image.getWidth());
        assertEquals(CrmQrRenderer.MIN_SIZE, ImageIO.read(new ByteArrayInputStream(qr.png("x", 10))).getWidth());
        assertEquals(CrmQrRenderer.MAX_SIZE, ImageIO.read(new ByteArrayInputStream(qr.png("x", 99_999))).getWidth());
    }

    @Test
    @DisplayName("SVG là vector hợp lệ có viền trắng và các ô đen; cùng link cho cùng kết quả")
    void svgIsVector() {
        String svg = qr.svg("https://moovpark.com/f/hoi-thao");
        assertTrue(svg.startsWith("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 "));
        assertTrue(svg.contains("fill=\"#fff\"") && svg.contains("fill=\"#000\" d=\"M"));
        assertTrue(svg.endsWith("</svg>"));
        assertEquals(svg, qr.svg("https://moovpark.com/f/hoi-thao"));
        assertTrue(!svg.equals(qr.svg("https://moovpark.com/f/khac")));
    }
}
