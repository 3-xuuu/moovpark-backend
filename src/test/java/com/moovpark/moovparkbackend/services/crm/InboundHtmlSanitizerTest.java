package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InboundHtmlSanitizerTest {

    private final InboundHtmlSanitizer sanitizer = new InboundHtmlSanitizer();

    @Test
    void stripsScriptsEventHandlersAndDangerousTags() {
        String dirty = "<p onclick=\"steal()\">Xin chào</p><script>alert(1)</script><iframe src=\"https://evil\"></iframe>"
                + "<form action=\"https://evil\"><input name=\"x\"></form><object data=\"x\"></object><style>body{display:none}</style>";

        String clean = sanitizer.sanitize(dirty).toLowerCase();

        assertTrue(clean.contains("xin chào"));
        for (String bad : new String[]{"<script", "onclick", "<iframe", "<form", "<input", "<object", "<style"}) {
            assertFalse(clean.contains(bad), bad + " phải bị loại: " + clean);
        }
    }

    @Test
    void removesImagesIncludingTrackingPixels() {
        String clean = sanitizer.sanitize("<p>Hi</p><img src=\"https://track.example/pixel.gif\" width=\"1\" height=\"1\">"
                + "<img src=\"data:image/png;base64,AAAA\">");

        assertFalse(clean.contains("<img"), clean);
        assertTrue(clean.contains("Hi"));
    }

    @Test
    void keepsSafeLinksButForcesRelAndTargetAndDropsScriptUrls() {
        String clean = sanitizer.sanitize("<a href=\"https://moovpark.com/x\">ok</a><a href=\"javascript:alert(1)\">bad</a>"
                + "<a href=\"mailto:a@b.vn\">mail</a>");

        assertTrue(clean.contains("href=\"https://moovpark.com/x\""), clean);
        assertTrue(clean.contains("rel=\"noopener noreferrer nofollow\""), clean);
        assertTrue(clean.contains("target=\"_blank\""), clean);
        assertFalse(clean.contains("javascript:"), clean);
        assertTrue(clean.contains("mailto:a@b.vn"), clean);
    }

    @Test
    void relativeLinksDoNotBecomeLinksIntoOurOwnDomain() {
        String clean = sanitizer.sanitize("<a href=\"/admin/crm\">x</a>");

        assertFalse(clean.contains("href=\"/admin/crm\""), clean);
    }

    @Test
    void keepsBasicFormattingAndHandlesEmptyInput() {
        assertTrue(sanitizer.sanitize("<b>đậm</b> <i>nghiêng</i><ul><li>một</li></ul>").contains("<b>đậm</b>"));
        assertEquals("", sanitizer.sanitize(null));
        assertEquals("", sanitizer.sanitize("   "));
    }

    @Test
    void capsVeryLongInput() {
        String huge = "<p>" + "a".repeat(500_000) + "</p>";

        assertTrue(sanitizer.sanitize(huge).length() <= 200_100);
    }
}
