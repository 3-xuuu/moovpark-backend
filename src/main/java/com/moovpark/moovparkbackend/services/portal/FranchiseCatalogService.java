package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.dto.response.portal.PartnerRegistrationResponse.CatalogDownload;
import com.moovpark.moovparkbackend.security.JwtService;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FranchiseCatalogService {
    private final JwtService jwtService;

    private static final String CENTER = "MOOVPARK_LICENSING";
    private static final String OS = "MOOVOS_FRANCHISE";
    private static final List<String> CENTER_CATALOGS = List.of("center", "standard", "flagship", "resort", "urban-cafe");

    public List<String> availableCatalogs(String productLine, String requestedLanguage) {
        String language = "vi".equals(requestedLanguage) ? "vi" : "en";
        return allowedCatalogs(productLine).stream()
                .filter(id -> resource(id, language).exists())
                .toList();
    }

    public List<CatalogDownload> issueDownloads(Integer registrationId, String productLine, String requestedLanguage) {
        if (registrationId == null || requestedLanguage == null) return List.of();

        String language = "vi".equals(requestedLanguage) ? "vi" : "en";
        List<String> available = availableCatalogs(productLine, language);
        if (available.isEmpty()) return List.of();

        String token = jwtService.generateFranchiseCatalogToken(registrationId.toString(), productLine, language);
        return available.stream()
                .map(id -> new CatalogDownload(id, "/portal/catalogs/" + id + "?token=" + token))
                .toList();
    }

    public ClassPathResource resolveDownload(String id, String token) {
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

        if (!allowedCatalogs(productLine).contains(id) || !("vi".equals(language) || "en".equals(language))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        ClassPathResource file = resource(id, language);
        if (!file.exists()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return file;
    }

    private List<String> allowedCatalogs(String productLine) {
        if (CENTER.equals(productLine)) return CENTER_CATALOGS;
        if (OS.equals(productLine)) return List.of("moov-os");
        return List.of();
    }

    private ClassPathResource resource(String document, String language) {
        return new ClassPathResource("franchise-catalogs/" + document + "-" + language + ".pdf");
    }
}
