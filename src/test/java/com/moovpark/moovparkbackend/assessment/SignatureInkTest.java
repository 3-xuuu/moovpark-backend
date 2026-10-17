package com.moovpark.moovparkbackend.assessment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class SignatureInkTest {

    private static List<List<double[]>> stroke(double[]... points) {
        return List.of(List.of(points));
    }

    @Test
    void rendersATransparentPngThatContainsInk() throws Exception {
        var ink = new SignatureInk(400, 150, stroke(new double[]{20, 100}, new double[]{120, 30}, new double[]{220, 110}));
        String uri = ink.toPngDataUri();
        assertThat(uri).startsWith("data:image/png;base64,");
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(uri.substring(uri.indexOf(',') + 1))));
        assertThat(image.getWidth()).isEqualTo(800);
        assertThat(image.getHeight()).isEqualTo(300);
        assertThat(image.getRGB(0, 0) >>> 24).as("corner stays transparent").isZero();
        boolean inked = false;
        for (int x = 0; x < image.getWidth() && !inked; x++)
            for (int y = 0; y < image.getHeight() && !inked; y++) inked = (image.getRGB(x, y) >>> 24) > 0;
        assertThat(inked).isTrue();
    }

    @Test
    void aSingleTapDrawsADot() {
        assertThat(new SignatureInk(300, 120, stroke(new double[]{50, 50})).toPngDataUri()).startsWith("data:image/png");
    }

    @Test
    void rejectsEmptyOversizedAndOutOfBoundsInk() {
        assertThatThrownBy(() -> new SignatureInk(400, 150, List.of()).toPngDataUri())
                .isInstanceOf(BusinessException.class).hasMessageContaining("Draw your signature");
        assertThatThrownBy(() -> new SignatureInk(50, 150, stroke(new double[]{1, 1})).toPngDataUri())
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> new SignatureInk(400, 150, stroke(new double[]{999, 1})).toPngDataUri())
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> new SignatureInk(400, 150, stroke(new double[]{Double.NaN, 1})).toPngDataUri())
                .isInstanceOf(BusinessException.class);
        List<double[]> many = new ArrayList<>();
        for (int i = 0; i < 8001; i++) many.add(new double[]{1, 1});
        assertThatThrownBy(() -> new SignatureInk(400, 150, List.of(many)).toPngDataUri())
                .isInstanceOf(BusinessException.class).hasMessageContaining("too complex");
    }
}
