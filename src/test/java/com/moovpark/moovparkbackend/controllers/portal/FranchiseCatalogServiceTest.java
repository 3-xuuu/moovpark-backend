package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.portal.FranchiseCatalogService;
import com.moovpark.moovparkbackend.services.portal.catalog.LocalDiskCatalogFileStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FranchiseCatalogServiceTest {
    private final JwtService jwt = new JwtService();
    private FranchiseCatalogService catalogs;

    @TempDir
    Path uploads;

    @BeforeEach
    void configureSigningKey() {
        catalogs = new FranchiseCatalogService(jwt, new LocalDiskCatalogFileStore(uploads.toString()));
        ReflectionTestUtils.setField(jwt, "secretKey", "test-only-signing-key-for-catalogs-".repeat(3));
    }

    @Test
    void successfulVietnameseRegistrationGrantsModelCatalogsAndSupportingDocuments() {
        var downloads = catalogs.issueDownloads(15, "MOOVPARK_LICENSING", "vi");
        assertTrue(downloads.stream().map(d -> d.id()).toList().containsAll(java.util.List.of("center", "standard")));
        assertFalse(downloads.stream().anyMatch(d -> d.id().equals("urban-cafe")), "Plus was merged into the resort model");
        for (var download : downloads) {
            String token = download.path().substring(download.path().indexOf("?token=") + 7);
            assertTrue(catalogs.resolveDownload(download.id(), token).fileName().endsWith("-VI.pdf"));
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
            assertEquals("Moov-Nest-Investment-Profile-EN.pdf",
                    catalogs.resolveDownload("standard", english).fileName());
        } else {
            assertEquals(HttpStatus.NOT_FOUND,
                    assertThrows(ResponseStatusException.class, () -> catalogs.resolveDownload("standard", english)).getStatusCode());
        }
        assertEquals(new ClassPathResource("franchise-catalogs/moov-os-vi.pdf").exists(),
                catalogs.availableCatalogs("MOOVOS_FRANCHISE", "vi").contains("moov-os"));
    }

    @Test
    void anUploadedFileIsOfferedInItsLanguageOnlyAndReplacesTheBundledOne() throws IOException {
        catalogs.upload("resort-design", "en", pdf("cafe.pdf", "uploaded-design"));
        catalogs.upload("standard", "vi", pdf("nest.pdf", "uploaded-profile"));

        assertTrue(catalogs.availableCatalogs("MOOVPARK_LICENSING", "en").contains("resort-design"));
        assertFalse(catalogs.availableCatalogs("MOOVPARK_LICENSING", "vi").contains("resort-design"));

        var standard = catalogs.resolveDownload("standard", token("MOOVPARK_LICENSING", "vi"));
        assertEquals("%PDF-1.7 uploaded-profile",
                new String(standard.resource().getContentAsByteArray(), StandardCharsets.US_ASCII));
        assertEquals("%PDF-1.7 uploaded-profile".length(), standard.size());
        assertEquals("Moov-Nest-Investment-Profile-VI.pdf", standard.fileName());

        catalogs.remove("standard", "vi");
        var bundled = new ClassPathResource("franchise-catalogs/standard-vi.pdf");
        assertEquals(bundled.contentLength(),
                catalogs.resolveDownload("standard", token("MOOVPARK_LICENSING", "vi")).size());
    }

    @Test
    void anUploadedDocumentStaysInsideItsProductLine() {
        catalogs.upload("policy", "vi", pdf("policy.pdf", "policy"));

        assertFalse(catalogs.availableCatalogs("MOOVOS_FRANCHISE", "vi").contains("policy"));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> catalogs.resolveDownload("policy", token("MOOVOS_FRANCHISE", "vi"))).getStatusCode());
    }

    @Test
    void theAdminListShowsEverySlotAndWhatHasBeenUploaded() {
        catalogs.upload("moov-os", "vi", pdf("os brochure.pdf", "os"));

        var slots = catalogs.slots();
        assertEquals(18, slots.size());
        var uploaded = slots.stream().filter(FranchiseCatalogService.CatalogSlot::uploaded).toList();
        assertEquals(List.of("moov-os"), uploaded.stream().map(FranchiseCatalogService.CatalogSlot::id).toList());
        assertEquals("os brochure.pdf", uploaded.get(0).originalName());
        assertEquals("MOOVOS_FRANCHISE", uploaded.get(0).productLine());
    }

    @Test
    void refusesFilesThatAreNotPdfsAndUnknownSlots() {
        var text = new MockMultipartFile("file", "a.pdf", "application/pdf", "hello".getBytes());
        assertThrows(BusinessException.class, () -> catalogs.upload("standard", "en", text));
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> catalogs.upload("urban-cafe", "vi", pdf("a.pdf", "a"))).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> catalogs.upload("standard", "../vi", pdf("a.pdf", "a"))).getStatusCode());
    }

    private String token(String productLine, String language) {
        return jwt.generateFranchiseCatalogToken("15", productLine, language);
    }

    private static MockMultipartFile pdf(String name, String body) {
        return new MockMultipartFile("file", name, "application/pdf", ("%PDF-1.7 " + body).getBytes());
    }
}
