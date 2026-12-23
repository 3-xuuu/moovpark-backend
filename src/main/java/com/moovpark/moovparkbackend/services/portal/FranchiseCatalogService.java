package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.dto.response.portal.PartnerRegistrationResponse.CatalogDownload;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.portal.catalog.CatalogFileStore;
import com.moovpark.moovparkbackend.utils.UploadContentGuard;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Franchise documents handed out after registration. A file uploaded by an administrator wins; the
 * PDFs bundled under {@code franchise-catalogs/} are only a fallback. New documents must be uploaded,
 * not committed: the repository and the image are public, so anything bundled is not really gated.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FranchiseCatalogService {
    private static final String CENTER = "MOOVPARK_LICENSING";
    private static final String OS = "MOOVOS_FRANCHISE";
    private static final List<String> LANGUAGES = List.of("vi", "en");
    private static final long MAX_BYTES = 50L * 1024 * 1024;

    /** Product line -> catalogue id -> download file name, in the order visitors see them. */
    private static final Map<String, Map<String, String>> CATALOGS = Map.of(
            CENTER, ordered(
                    "center", "MoovPark-Center-Brochure",
                    "standard", "Moov-Nest-Investment-Profile",
                    "standard-design", "Moov-Nest-Design-Estimate",
                    "resort", "Moov-Island-Urban-Cafe-Investment-Profile",
                    "resort-design", "Moov-Island-Urban-Cafe-Design-Estimate",
                    "flagship", "Moov-Planet-Investment-Profile",
                    "flagship-design", "Moov-Planet-Design-Estimate",
                    "policy", "MoovPark-Franchise-Affiliate-Policy"),
            OS, ordered("moov-os", "Moov-OS-Brochure"));

    private final JwtService jwtService;
    private final CatalogFileStore store;

    public record CatalogFile(Resource resource, long size, String fileName) {}

    /** One document in one language, as the admin page shows it. */
    public record CatalogSlot(String id, String language, String productLine, boolean bundled,
                              boolean uploaded, String originalName, Long size, Instant uploadedAt) {}

    public List<String> availableCatalogs(String productLine, String requestedLanguage) {
        String language = language(requestedLanguage);
        Map<String, CatalogFileStore.StoredCatalog> uploaded = uploadedOrNone();
        return allowedCatalogs(productLine).keySet().stream()
                .filter(id -> uploaded.containsKey(key(id, language)) || bundled(id, language).exists())
                .toList();
    }

    public List<CatalogDownload> issueDownloads(Integer registrationId, String productLine, String requestedLanguage) {
        if (registrationId == null || requestedLanguage == null) return List.of();

        String language = language(requestedLanguage);
        List<String> available = availableCatalogs(productLine, language);
        if (available.isEmpty()) return List.of();

        String token = jwtService.generateFranchiseCatalogToken(registrationId.toString(), productLine, language);
        return available.stream()
                .map(id -> new CatalogDownload(id, "/portal/catalogs/" + id + "?token=" + token))
                .toList();
    }

    public CatalogFile resolveDownload(String id, String token) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        String productLine;
        String language;
        try {
            var claims = jwtService.claimsOf(token);
            if (!"franchise_catalog".equals(claims.get("type"))) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
            }
            productLine = (String) claims.get("productLine");
            language = (String) claims.get("language");
        } catch (JwtException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        String name = allowedCatalogs(productLine).get(id);
        if (name == null || !LANGUAGES.contains(language)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        String fileName = name + "-" + language.toUpperCase() + ".pdf";

        var uploaded = store.open(key(id, language));
        if (uploaded.isPresent()) {
            return new CatalogFile(uploaded.get().resource(), uploaded.get().size(), fileName);
        }
        ClassPathResource file = bundled(id, language);
        if (!file.exists()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        try {
            return new CatalogFile(file, file.contentLength(), fileName);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    public List<CatalogSlot> slots() {
        Map<String, CatalogFileStore.StoredCatalog> uploaded = uploaded();
        List<CatalogSlot> slots = new ArrayList<>();
        for (String productLine : List.of(CENTER, OS)) {
            for (String id : CATALOGS.get(productLine).keySet()) {
                for (String language : LANGUAGES) {
                    slots.add(slot(productLine, id, language, uploaded.get(key(id, language))));
                }
            }
        }
        return slots;
    }

    public CatalogSlot upload(String id, String language, MultipartFile file) {
        String productLine = requireSlot(id, language);
        if (file == null || file.isEmpty()) throw new BusinessException("Document file is required");
        if (file.getSize() > MAX_BYTES) throw new BusinessException("File size exceeds limit of 50MB");
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("Cannot read uploaded file.");
        }
        if (!new String(bytes, 0, Math.min(bytes.length, 4), java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF")) {
            throw new BusinessException("Only PDF documents are allowed");
        }
        UploadContentGuard.assertSafe(bytes, ".pdf");
        store.save(key(id, language), file.getOriginalFilename(), bytes);
        log.info("Franchise catalogue {} uploaded ({} bytes)", key(id, language), bytes.length);
        return slot(productLine, id, language, uploaded().get(key(id, language)));
    }

    public void remove(String id, String language) {
        requireSlot(id, language);
        store.delete(key(id, language));
        log.info("Franchise catalogue {} removed", key(id, language));
    }

    private CatalogSlot slot(String productLine, String id, String language, CatalogFileStore.StoredCatalog file) {
        return new CatalogSlot(id, language, productLine, bundled(id, language).exists(), file != null,
                file == null ? null : file.originalName(),
                file == null ? null : file.size(),
                file == null ? null : file.uploadedAt());
    }

    /** Returns the product line that owns the slot. */
    private String requireSlot(String id, String language) {
        if (LANGUAGES.contains(language)) {
            for (var entry : CATALOGS.entrySet()) {
                if (entry.getValue().containsKey(id)) return entry.getKey();
            }
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private Map<String, CatalogFileStore.StoredCatalog> uploaded() {
        return store.list().stream()
                .collect(Collectors.toMap(CatalogFileStore.StoredCatalog::key, Function.identity()));
    }

    /** Public pages keep offering the bundled files when storage cannot be listed. */
    private Map<String, CatalogFileStore.StoredCatalog> uploadedOrNone() {
        try {
            return uploaded();
        } catch (RuntimeException e) {
            log.warn("Could not list uploaded franchise catalogues: {}", e.getMessage());
            return Map.of();
        }
    }

    private static Map<String, String> allowedCatalogs(String productLine) {
        return productLine == null ? Map.of() : CATALOGS.getOrDefault(productLine, Map.of());
    }

    private static String language(String requested) {
        return "vi".equals(requested) ? "vi" : "en";
    }

    private static String key(String id, String language) {
        return id + "-" + language;
    }

    private static ClassPathResource bundled(String id, String language) {
        return new ClassPathResource("franchise-catalogs/" + key(id, language) + ".pdf");
    }

    private static Map<String, String> ordered(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) map.put(pairs[i], pairs[i + 1]);
        return map;
    }
}
