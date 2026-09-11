package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class PhoneBlindIndexTest {

    private PhoneBlindIndex index;

    @BeforeEach
    void setUp() {
        index = new PhoneBlindIndex();
        ReflectionTestUtils.setField(index, "indexKeyBase64",
                Base64.getEncoder().encodeToString(new byte[32]));
        index.init();
    }

    @Test
    void normalizeKeepsDigitsOnly() {
        assertEquals("84912345678", PhoneBlindIndex.normalize("+84 912-345.678"));
        assertNull(PhoneBlindIndex.normalize("abc"));
        assertNull(PhoneBlindIndex.normalize(null));
    }

    @Test
    void tailIsLastFourDigits() {
        assertEquals("5678", PhoneBlindIndex.tail("0912 345 678"));
        assertEquals("123", PhoneBlindIndex.tail("123"));
        assertNull(PhoneBlindIndex.tail(""));
    }

    @Test
    void hashIsDeterministicAndFormatInsensitive() {
        assertEquals(index.hash("0912345678"), index.hash("0912-345-678"));
        assertNotEquals(index.hash("0912345678"), index.hash("0912345679"));
        assertNull(index.hash("   "));
    }

    @Test
    void searchTermsClassifiesByDigitCount() {
        var exact = index.searchTerms("0912 345 678");
        assertEquals(index.hash("0912345678"), exact.phoneHash());
        assertEquals("", exact.phoneTail());

        var tail = index.searchTerms("5678");
        assertEquals("", tail.phoneHash());
        assertEquals("5678", tail.phoneTail());

        // 1-2 chữ số: quá ngắn để coi là SĐT.
        assertEquals(PhoneBlindIndex.SearchTerms.NONE, index.searchTerms("12"));
        // Tên có lẫn số → không phải SĐT.
        assertEquals(PhoneBlindIndex.SearchTerms.NONE, index.searchTerms("Nguyen 0912"));
        assertEquals(PhoneBlindIndex.SearchTerms.NONE, index.searchTerms("Nguyen Van A"));
        assertEquals(PhoneBlindIndex.SearchTerms.NONE, index.searchTerms(""));
    }
}
