package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.portal.FranchiseCatalogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class FranchiseCatalogServiceTest {
    private final JwtService jwt = new JwtService();
    private final FranchiseCatalogService catalogs = new FranchiseCatalogService(jwt);

    @BeforeEach
    void configureSigningKey() {
        ReflectionTestUtils.setField(jwt, "secretKey", "test-only-signing-key-for-catalogs-".repeat(3));
    }

    @Test
    void successfulVietnameseRegistrationGrantsModelCatalogsAndSupportingDocuments() {
        var downloads = catalogs.issueDownloads(15, "MOOVPARK_LICENSING", "vi");
        assertTrue(downloads.stream().map(d -> d.id()).toList().containsAll(java.util.List.of("center", "standard")));
        assertFalse(downloads.stream().anyMatch(d -> d.id().equals("urban-cafe")), "Plus was merged into the resort model");
        for (var download : downloads) {
            String token = download.path().substring(download.path().indexOf("?token=") + 7);
            assertEquals(download.id() + "-vi.pdf",
                    catalogs.resolveDownload(download.id(), token).getFilename());
            assertFalse(jwt.isAccessToken(token));
        }
        String token = jwt.generateFranchiseCatalogToken("15", "MOOVPARK_LICENSING", "vi");
        for (String id : java.util.List.of("flagship", "resort")) {
            boolean exists = new ClassPathResource("franchise-catalogs/" + id + "-vi.pdf").exists();
            assertEquals(exists, downloads.stream().anyMatch(download -> download.id().equals(id)));
            if (!exists) {
                assertEquals(HttpStatus.NOT_FOUND,
                        assertThrows(ResponseStatusException.class, () -> catalogs.resolveDownload(id, token)).getStatusCode());
            }
        }
    }

    @Test
    void rejectsMissingInvalidOrWrongProductGrants() {
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ResponseStatusException.class, () -> catalogs.resolveDownload("standard", null)).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ResponseStatusException.class, () -> catalogs.resolveDownload("standard", "invalid")).getStatusCode());
        String os = jwt.generateFranchiseCatalogToken("15", "MOOVOS_FRANCHISE", "vi");
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class, () -> catalogs.resolveDownload("standard", os)).getStatusCode());
    }

    @Test
    void missingEnglishAndMoovOsDocumentsAreNotReplacedWithVietnameseFiles() {
        assertEquals(catalogs.availableCatalogs("MOOVPARK_LICENSING", "en"),
                catalogs.availableCatalogs("MOOVPARK_LICENSING", "th"));
        String english = jwt.generateFranchiseCatalogToken("15", "MOOVPARK_LICENSING", "en");
        boolean standardEn = new ClassPathResource("franchise-catalogs/standard-en.pdf").exists();
        if (standardEn) {
            assertEquals("standard-en.pdf", catalogs.resolveDownload("standard", english).getFilename());
        } else {
            assertEquals(HttpStatus.NOT_FOUND,
                    assertThrows(ResponseStatusException.class, () -> catalogs.resolveDownload("standard", english)).getStatusCode());
        }
        assertEquals(new ClassPathResource("franchise-catalogs/moov-os-vi.pdf").exists(),
                catalogs.availableCatalogs("MOOVOS_FRANCHISE", "vi").contains("moov-os"));
    }
}
