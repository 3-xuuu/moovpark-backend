package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UploadContentGuardTest {

    private static byte[] bytes(int... values) {
        byte[] out = new byte[values.length];
        for (int i = 0; i < values.length; i++) out[i] = (byte) values[i];
        return out;
    }

    private static byte[] text(String s) {
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static final byte[] JPEG = bytes(0xFF, 0xD8, 0xFF, 0xE0, 0, 0x10, 'J', 'F', 'I', 'F');
    private static final byte[] PNG = bytes(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0);
    private static final byte[] PDF = text("%PDF-1.7\n1 0 obj");
    private static final byte[] EXE = bytes('M', 'Z', 0x90, 0, 3, 0, 0, 0);

    @Test
    void acceptsGenuineFiles() {
        assertThatCode(() -> UploadContentGuard.assertSafe(JPEG, ".jpg")).doesNotThrowAnyException();
        assertThatCode(() -> UploadContentGuard.assertSafe(PNG, ".png")).doesNotThrowAnyException();
        assertThatCode(() -> UploadContentGuard.assertSafe(PDF, ".pdf")).doesNotThrowAnyException();
        assertThatCode(() -> UploadContentGuard.assertSafe(text("PK\u0003\u0004rest"), ".docx")).doesNotThrowAnyException();
        assertThatCode(() -> UploadContentGuard.assertSafe(text("plain notes"), ".txt")).doesNotThrowAnyException();
        assertThatCode(() -> UploadContentGuard.assertSafe(JPEG, "")).doesNotThrowAnyException();
    }

    @Test
    void rejectsExecutablesWhateverTheyAreCalled() {
        for (String ext : new String[]{".jpg", ".pdf", ".png", ".docx", ""}) {
            assertThatThrownBy(() -> UploadContentGuard.assertSafe(EXE, ext)).as(ext).isInstanceOf(BusinessException.class);
        }
        assertThatThrownBy(() -> UploadContentGuard.assertSafe(bytes(0x7F, 'E', 'L', 'F', 2, 1), ".bin"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> UploadContentGuard.assertSafe(text("#!/bin/sh\nrm -rf /"), ".txt"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void rejectsMarkupDisguisedAsOtherFiles() {
        assertThatThrownBy(() -> UploadContentGuard.assertSafe(text("<!DOCTYPE html><html></html>"), ".pdf"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> UploadContentGuard.assertSafe(text("  \n<script>alert(1)</script>"), ".txt"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> UploadContentGuard.assertSafe(text("<svg onload=alert(1)>"), ".png"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> UploadContentGuard.assertSafe(text("<?php system($_GET[0]); ?>"), ".jpg"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void rejectsDangerousExtensions() {
        for (String ext : new String[]{".exe", ".HTML", ".htm", ".js", ".sh", ".bat", ".php", ".jar"}) {
            assertThatThrownBy(() -> UploadContentGuard.assertSafe(text("harmless"), ext)).as(ext)
                    .isInstanceOf(BusinessException.class);
        }
    }

    @Test
    void imageAndPdfExtensionsMustMatchTheirOwnSignature() {
        assertThatThrownBy(() -> UploadContentGuard.assertSafe(PDF, ".jpg")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> UploadContentGuard.assertSafe(JPEG, ".png")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> UploadContentGuard.assertSafe(text("not a pdf"), ".pdf")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> UploadContentGuard.assertSafe(JPEG, ".pdf")).isInstanceOf(BusinessException.class);
    }
}
