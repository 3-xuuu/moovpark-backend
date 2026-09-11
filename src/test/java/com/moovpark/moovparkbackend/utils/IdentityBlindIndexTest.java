package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IdentityBlindIndexTest {

    private IdentityBlindIndex index;

    @BeforeEach
    void setUp() {
        index = new IdentityBlindIndex();
        ReflectionTestUtils.setField(index, "indexKeyBase64",
                Base64.getEncoder().encodeToString(new byte[32]));
        index.init();
    }

    @Test
    void hashIsCaseAndWhitespaceInsensitive() {
        assertEquals(index.hash("Anh@Example.com"), index.hash("  anh@example.com "));
        assertNotEquals(index.hash("anh@example.com"), index.hash("anh@example.co"));
        assertNull(index.hash("   "));
        assertNull(index.hash(null));
    }

    @Test
    void staticHelpersDelegateToInstance() {
        assertEquals(index.hash("admin"), IdentityBlindIndex.hashOf("ADMIN"));
        assertEquals(List.of(index.hash("a@x.com"), index.hash("b@x.com")),
                IdentityBlindIndex.hashAll(List.of("a@x.com", "B@X.COM")));
    }

    @Test
    void searchHashOnlyForEmailLikeInput() {
        assertEquals(index.hash("anh@example.com"), IdentityBlindIndex.searchHash("anh@example.com"));
        assertEquals("", IdentityBlindIndex.searchHash("Nguyen Van A"));
        assertEquals("", IdentityBlindIndex.searchHash(""));
        assertEquals("", IdentityBlindIndex.searchHash(null));
    }
}
